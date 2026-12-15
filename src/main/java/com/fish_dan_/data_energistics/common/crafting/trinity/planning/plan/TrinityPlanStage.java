package com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.IntAVLTreeSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import it.unimi.dsi.fastutil.ints.IntSortedSets;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;

import java.math.BigInteger;

/**
 * One dependency-addressable execution stage produced by DAG propagation or compressed cyclic scheduling.
 *
 * @param index           stable stage index
 * @param cycleStage      whether this stage belongs to a repeat block
 * @param dependencies    stages that must complete before this stage becomes ready
 * @param firings         compact pattern/variant firing vector
 * @param requiredAtStart minimum balances required before the stage starts
 * @param netChange       exact signed balance change after all firings complete
 */
public record TrinityPlanStage(
                               int index,
                               boolean cycleStage,
                               IntSet dependencies,
                               ObjectList<TrinityPlanPatternFiring> firings,
                               Object2ObjectMap<AEKey, BigInteger> requiredAtStart,
                               Object2ObjectMap<AEKey, BigInteger> netChange) {

    /**
     * Validates the owned execution surface and rejects ambiguous duplicate firing entries.
     */
    public TrinityPlanStage {
        if (index < 0 || firings.isEmpty()) {
            throw new IllegalArgumentException("A Trinity stage requires an index, dependencies and firings");
        }
        if (dependencies.isEmpty()) {
            dependencies = IntSortedSets.EMPTY_SET;
        } else if (dependencies.size() == 1) {
            int dependency = dependencies.iterator().nextInt();
            if (dependency < 0 || dependency == index) {
                throw new IllegalArgumentException("A Trinity stage dependency must reference another stage");
            }
            dependencies = IntSortedSets.singleton(dependency);
        } else {
            IntSortedSet sortedDependencies = new IntAVLTreeSet();
            for (int dependency : dependencies) {
                if (dependency < 0 || dependency == index) {
                    throw new IllegalArgumentException("A Trinity stage dependency must reference another stage");
                }
                sortedDependencies.add(dependency);
            }
            dependencies = IntSortedSets.unmodifiable(sortedDependencies);
        }
        firings = FastUtilCollections.immutableList(firings);
        if (firings.size() > 1) {
            record Binding(TrinityPatternIdentity pattern, int ordinal) {}
            ObjectSet<Binding> bindings = new ObjectOpenHashSet<>(firings.size());
            for (TrinityPlanPatternFiring firing : firings) {
                var binding = new Binding(firing.patternIdentity(), firing.variantOrdinal());
                if (!bindings.add(binding)) {
                    throw new IllegalArgumentException("A Trinity stage must aggregate duplicate pattern bindings");
                }
            }
        }
        requiredAtStart = TrinityPlanAmounts.validatePositive(requiredAtStart, "stage start");
        netChange = TrinityPlanAmounts.validateSignedNonZero(netChange, "stage net change");
    }
}
