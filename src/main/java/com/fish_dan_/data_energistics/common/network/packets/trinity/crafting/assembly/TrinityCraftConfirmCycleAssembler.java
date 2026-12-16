package com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.assembly;

import com.fish_dan_.data_energistics.common.crafting.display.CraftingDisplayAmount;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.diagnostic.TrinityCraftingExactShortage;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.diagnostic.TrinityCraftingUnresolvedDemand;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleHeader;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleMaterialContribution;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleSummary;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingExactPlanAmounts;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCyclePayload;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.ExactPlanAmounts;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.ExactPlanBytes;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.ExactShortage;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.Header;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.InventoryUsage;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.Material;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCycleRecord.UnresolvedDemand;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Optional;

/**
 * Reassembles independently delivered batches on the owning menu thread and exposes no partial state.
 */
public final class TrinityCraftConfirmCycleAssembler {

    private final Int2ObjectMap<Assembly> assemblies = new Int2ObjectOpenHashMap<>();

    /** Accepts one validated batch and publishes exactly once after all unique batches arrive. */
    public Optional<CompletedSummary> accept(TrinityCraftConfirmCyclePayload payload) {
        Assembly assembly = this.assemblies.get(payload.containerId());
        if (assembly != null && payload.revision() < assembly.revision) {
            return Optional.empty();
        }
        if (assembly == null || payload.revision() > assembly.revision) {
            assembly = new Assembly(payload.revision(), payload.batchCount(), payload.totalRecordCount());
            this.assemblies.put(payload.containerId(), assembly);
        }
        return assembly.accept(payload);
    }

    /** Drops all state when the client replaces the active confirmation menu instance. */
    public void clear() {
        this.assemblies.clear();
    }

    private static TrinityCraftingCycleSummary rebuildSummary(
                                                              Int2ObjectMap<ObjectList<TrinityCraftConfirmCycleRecord>> batches) {
        ObjectArrayList<TrinityCraftingCycleHeader> cycles = new ObjectArrayList<>();
        ObjectArrayList<TrinityCraftingCycleMaterialContribution> contributions = new ObjectArrayList<>();
        Object2IntLinkedOpenHashMap<AEKey> inventoryUsage = new Object2IntLinkedOpenHashMap<>();
        ObjectArrayList<TrinityCraftingExactShortage> exactShortages = new ObjectArrayList<>();
        ObjectArrayList<TrinityCraftingUnresolvedDemand> unresolvedDemands = new ObjectArrayList<>();
        ObjectArrayList<TrinityCraftingExactPlanAmounts> exactPlanAmounts = new ObjectArrayList<>();
        Optional<CraftingDisplayAmount> exactBytes = Optional.empty();
        for (int batch = 0; batch < batches.size(); batch++) {
            for (TrinityCraftConfirmCycleRecord record : batches.get(batch)) {
                switch (record) {
                    case Header entry -> cycles.add(entry.value());
                    case Material entry -> contributions.add(entry.value());
                    case ExactShortage entry -> exactShortages.add(entry.value());
                    case UnresolvedDemand entry -> unresolvedDemands.add(entry.value());
                    case ExactPlanAmounts entry -> exactPlanAmounts.add(entry.value());
                    case ExactPlanBytes entry -> {
                        if (exactBytes.isPresent()) {
                            throw new IllegalArgumentException(
                                    "Trinity crafting confirmation summary repeats exact plan bytes");
                        }
                        exactBytes = Optional.of(entry.value());
                    }
                    case InventoryUsage entry -> {
                        if (inventoryUsage.containsKey(entry.key())) {
                            throw new IllegalArgumentException(
                                    "Trinity crafting confirmation summary repeats an inventory usage record");
                        }
                        inventoryUsage.put(entry.key(), entry.basisPoints());
                    }
                }
            }
        }
        return TrinityCraftingCycleSummary.create(
                inventoryUsage,
                cycles,
                contributions,
                exactShortages,
                unresolvedDemands,
                exactPlanAmounts,
                exactBytes);
    }

    /** One complete summary revision ready for delivery to its matching menu. */
    public record CompletedSummary(int containerId, long revision, TrinityCraftingCycleSummary summary) {}

    /** Mutable state for exactly one container revision. */
    private static final class Assembly {

        private final long revision;
        private final int batchCount;
        private final int totalRecordCount;
        private final Int2ObjectMap<ObjectList<TrinityCraftConfirmCycleRecord>> batches = new Int2ObjectOpenHashMap<>();
        private int receivedRecordCount;
        private boolean published;

        private Assembly(long revision, int batchCount, int totalRecordCount) {
            this.revision = revision;
            this.batchCount = batchCount;
            this.totalRecordCount = totalRecordCount;
        }

        private Optional<CompletedSummary> accept(TrinityCraftConfirmCyclePayload payload) {
            if (payload.batchCount() != this.batchCount || payload.totalRecordCount() != this.totalRecordCount) {
                throw new IllegalArgumentException(
                        "Trinity crafting confirmation batch metadata changed within one revision");
            }
            if (this.published || this.batches.containsKey(payload.batchIndex())) {
                throw new IllegalArgumentException("Duplicate Trinity crafting confirmation batch");
            }

            this.batches.put(payload.batchIndex(), payload.records());
            this.receivedRecordCount = Math.addExact(this.receivedRecordCount, payload.records().size());
            if (this.receivedRecordCount > this.totalRecordCount) {
                throw new IllegalArgumentException(
                        "Trinity crafting confirmation batches exceed their declared total");
            }
            if (this.batches.size() != this.batchCount) {
                return Optional.empty();
            }
            if (this.receivedRecordCount != this.totalRecordCount) {
                throw new IllegalArgumentException(
                        "Trinity crafting confirmation batches do not match their declared total");
            }

            TrinityCraftingCycleSummary summary = rebuildSummary(this.batches);
            this.batches.clear();
            this.published = true;
            return Optional.of(new CompletedSummary(payload.containerId(), this.revision, summary));
        }
    }
}
