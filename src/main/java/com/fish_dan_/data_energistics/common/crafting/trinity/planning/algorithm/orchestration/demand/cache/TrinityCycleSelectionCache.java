package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.cache;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.TrinityCycleDemand;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleUnitProof;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.selection.TrinityCycleSelection;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.function.Supplier;

/**
 * Thread-confined LRU owned by one graph demand search, surviving only its journal rollbacks.
 * Topology, mode and limits are fixed by that owner. Complete demand, inventory, supply and structural
 * unit-proof values distinguish subproblems. Only fully verified selections are retained; failures never
 * become negative cache entries. The caller must check cancellation/deadline before every lookup.
 */
public final class TrinityCycleSelectionCache {

    private static final int ENTRY_LIMIT = 128;
    private static final int VALUE_LIMIT = 32768;
    private final Object2ObjectLinkedOpenHashMap<Key, Entry> entries = new Object2ObjectLinkedOpenHashMap<>();
    private int retainedValues;

    /** Reuses a proved selection without charging its historical solver time or search states again. */
    public TrinityAlgorithmResult<TrinityCycleSelection> select(
                                                                int componentIndex, TrinityCycleDemand demand,
                                                                Object2ObjectMap<AEKey, BigInteger> inventory, ObjectSet<AEKey> producibleInputs,
                                                                @Nullable TrinityCycleUnitProof unitProof,
                                                                Supplier<TrinityAlgorithmResult<TrinityCycleSelection>> calculation) {
        // A lookup never retains the caller's mutable journal. Freeze only successful, cacheable selections.
        if (!this.entries.isEmpty()) {
            var hit = this.entries.getAndMoveToLast(new Key(componentIndex, demand, inventory, producibleInputs, unitProof));
            if (hit != null) return TrinityAlgorithmResult.success(hit.selection());
        }
        TrinityAlgorithmResult<TrinityCycleSelection> result = calculation.get();
        if (!result.successful()) return result;
        TrinityCycleSelection selected = result.value();
        long values = (long) inventory.size() + producibleInputs.size() +
                demand.settledWithdrawals().size() + demand.terminalBalanceLowerBounds().size() +
                demand.requiredNetChangeLowerBounds().size() + demand.finalBalanceLowerBounds().size() + demand.netNewKeys().size() +
                selected.prefixOrder().size() + selected.localOrder().size() + selected.suffixOrder().size() +
                selected.minimumSeed().size() + selected.initialInputs().size() + selected.netChange().size() +
                selected.exportableNet().size() + selected.retainedSeed().size();
        if (unitProof != null) values += (long) unitProof.order().size() + unitProof.firings().size() +
                unitProof.netChange().size() + unitProof.internalSeed().size() + unitProof.externalInput().size();
        if (values > VALUE_LIMIT) return result;
        var frozenDemand = new TrinityCycleDemand(
                copy(demand.settledWithdrawals()), copy(demand.terminalBalanceLowerBounds()),
                copy(demand.requiredNetChangeLowerBounds()), FastUtilCollections.immutableSet(demand.netNewKeys()),
                copy(demand.finalBalanceLowerBounds()));
        var key = new Key(componentIndex, frozenDemand, copy(inventory),
                FastUtilCollections.immutableSet(producibleInputs), unitProof);
        while (this.entries.size() >= ENTRY_LIMIT || this.retainedValues + values > VALUE_LIMIT) {
            this.retainedValues -= this.entries.removeFirst().values();
        }
        TrinityCycleSelection cached = new TrinityCycleSelection(
                selected.componentIndex(), FastUtilCollections.immutableList(selected.prefixOrder()),
                FastUtilCollections.immutableList(selected.localOrder()), selected.repetitions(), FastUtilCollections.immutableList(selected.suffixOrder()),
                copy(selected.minimumSeed()), copy(selected.initialInputs()), copy(selected.netChange()), copy(selected.exportableNet()),
                0, 0L, selected.quality(), copy(selected.retainedSeed()), 0);
        this.entries.putAndMoveToLast(key, new Entry(cached, (int) values));
        this.retainedValues += (int) values;
        return result;
    }

    private static Object2ObjectMap<AEKey, BigInteger> copy(Object2ObjectMap<AEKey, BigInteger> values) {
        return FastUtilCollections.immutableMap(values);
    }

    private record Key(int componentIndex, TrinityCycleDemand demand, Object2ObjectMap<AEKey, BigInteger> inventory,
                       ObjectSet<AEKey> producibleInputs, @Nullable TrinityCycleUnitProof unitProof) {}

    private record Entry(TrinityCycleSelection selection, int values) {}
}
