package com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model;

import com.fish_dan_.data_energistics.common.crafting.display.CraftingDisplayAmount;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.diagnostic.TrinityCraftingExactShortage;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.diagnostic.TrinityCraftingUnresolvedDemand;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;

import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Immutable, network-friendly cycle and material statistics projected from one executable or diagnosed Trinity plan.
 *
 * <p>
 * Cycle headers, material contributions and inventory usage percentages remain separate so a transport can flatten
 * and
 * batch each record family without depending on the server-side plan classes. The factory rebuilds the indexes used
 * by the confirmation screen and rejects partial or contradictory transports before publishing the summary.
 * </p>
 */
public final class TrinityCraftingCycleSummary {

    /** One hundred percent expressed as hundredths of a percentage point. */
    public static final int MAX_INVENTORY_USAGE_BASIS_POINTS = 10_000;

    private final Object2IntMap<AEKey> inventoryUsageBasisPoints;
    private final ObjectList<TrinityCraftingCycleHeader> cycles;
    private final ObjectList<TrinityCraftingCycleMaterialContribution> contributions;
    private final Object2ObjectMap<AEKey, ObjectList<TrinityCraftingCycleMaterialContribution>> contributionsByKey;
    private final ObjectList<TrinityCraftingExactShortage> exactShortages;
    private final Object2ObjectMap<AEKey, TrinityCraftingExactShortage> exactShortagesByKey;
    private final ObjectList<TrinityCraftingUnresolvedDemand> unresolvedDemands;
    private final Object2ObjectMap<AEKey, TrinityCraftingUnresolvedDemand> unresolvedDemandsByKey;
    private final ObjectList<TrinityCraftingExactPlanAmounts> exactPlanAmounts;
    private final Object2ObjectMap<AEKey, TrinityCraftingExactPlanAmounts> exactPlanAmountsByKey;
    private final Optional<CraftingDisplayAmount> exactBytes;

    private TrinityCraftingCycleSummary(Object2IntMap<AEKey> inventoryUsageBasisPoints,
                                        ObjectList<TrinityCraftingCycleHeader> cycles,
                                        ObjectList<TrinityCraftingCycleMaterialContribution> contributions,
                                        ObjectList<TrinityCraftingExactShortage> exactShortages,
                                        ObjectList<TrinityCraftingUnresolvedDemand> unresolvedDemands,
                                        ObjectList<TrinityCraftingExactPlanAmounts> exactPlanAmounts,
                                        Optional<CraftingDisplayAmount> exactBytes) {
        this.inventoryUsageBasisPoints = copyInventoryUsage(inventoryUsageBasisPoints);
        this.cycles = copyAndValidateCycles(cycles);
        this.contributions = copyAndValidateContributions(contributions, this.cycles);
        this.contributionsByKey = indexContributions(this.contributions);
        this.exactShortages = copyExactShortages(exactShortages);
        this.exactShortagesByKey = indexExactShortages(this.exactShortages);
        this.unresolvedDemands = copyUnresolvedDemands(unresolvedDemands, this.exactShortagesByKey.keySet());
        this.unresolvedDemandsByKey = indexUnresolvedDemands(this.unresolvedDemands);
        this.exactPlanAmounts = new ObjectImmutableList<>(exactPlanAmounts);
        this.exactPlanAmountsByKey = indexExactPlanAmounts(this.exactPlanAmounts);
        this.exactBytes = exactBytes;
    }

    /**
     * Rebuilds an executable summary from the original three record families used by the network representation.
     *
     * @param inventoryUsageBasisPoints inventory usage percentages in hundredths of a percentage point
     * @param cycles                    cycle header records
     * @param contributions             material membership records
     * @return validated immutable summary with stable cycle and per-key ordering
     */
    public static TrinityCraftingCycleSummary create(Object2IntMap<AEKey> inventoryUsageBasisPoints,
                                                     ObjectList<TrinityCraftingCycleHeader> cycles,
                                                     ObjectList<TrinityCraftingCycleMaterialContribution> contributions) {
        return create(
                inventoryUsageBasisPoints,
                cycles,
                contributions,
                ObjectList.of(),
                ObjectList.of(),
                ObjectList.of(),
                Optional.empty());
    }

    /**
     * Rebuilds one complete executable or diagnostic summary from all typed transport families.
     */
    public static TrinityCraftingCycleSummary create(
                                                     Object2IntMap<AEKey> inventoryUsageBasisPoints,
                                                     ObjectList<TrinityCraftingCycleHeader> cycles,
                                                     ObjectList<TrinityCraftingCycleMaterialContribution> contributions,
                                                     ObjectList<TrinityCraftingExactShortage> exactShortages,
                                                     ObjectList<TrinityCraftingUnresolvedDemand> unresolvedDemands,
                                                     ObjectList<TrinityCraftingExactPlanAmounts> exactPlanAmounts,
                                                     Optional<CraftingDisplayAmount> exactBytes) {
        return new TrinityCraftingCycleSummary(
                inventoryUsageBasisPoints,
                cycles,
                contributions,
                exactShortages,
                unresolvedDemands,
                exactPlanAmounts,
                exactBytes);
    }

    /**
     * @return inventory usage percentages keyed by every material withdrawn from ME storage
     */
    public Object2IntMap<AEKey> inventoryUsageBasisPoints() {
        return this.inventoryUsageBasisPoints;
    }

    /**
     * @return cycle headers sorted by stable repeat-block index with contiguous display ordinals
     */
    public ObjectList<TrinityCraftingCycleHeader> cycles() {
        return this.cycles;
    }

    /**
     * @return material contribution records grouped in stable cycle order
     */
    public ObjectList<TrinityCraftingCycleMaterialContribution> contributions() {
        return this.contributions;
    }

    /** @return exact shortages in stable transport order */
    public ObjectList<TrinityCraftingExactShortage> exactShortages() {
        return this.exactShortages;
    }

    /** @return unresolved demands in stable transport order */
    public ObjectList<TrinityCraftingUnresolvedDemand> unresolvedDemands() {
        return this.unresolvedDemands;
    }

    /** @return exact confirmation-table rows in stable transport order */
    public ObjectList<TrinityCraftingExactPlanAmounts> exactPlanAmounts() {
        return this.exactPlanAmounts;
    }

    /** @return exact compact-plan byte charge, absent for non-executable diagnostics */
    public Optional<CraftingDisplayAmount> exactBytes() {
        return this.exactBytes;
    }

    /** Looks up an exact finite-input shortage for one material. */
    public Optional<TrinityCraftingExactShortage> exactShortage(AEKey key) {
        return Optional.ofNullable(this.exactShortagesByKey.get(key));
    }

    /** Looks up an unresolved intermediate demand for one material. */
    public Optional<TrinityCraftingUnresolvedDemand> unresolvedDemand(AEKey key) {
        return Optional.ofNullable(this.unresolvedDemandsByKey.get(key));
    }

    /** Looks up exact stored, missing and crafting counters for one table row. */
    public Optional<TrinityCraftingExactPlanAmounts> exactPlanAmounts(AEKey key) {
        return Optional.ofNullable(this.exactPlanAmountsByKey.get(key));
    }

    /**
     * Looks up the percentage of one material's current ME inventory consumed by this plan.
     *
     * @param key material shown by the confirmation table
     * @return hundredths of a percentage point capped at 100%, or empty when the material is not withdrawn
     */
    public OptionalInt inventoryUsage(AEKey key) {
        int basisPoints = this.inventoryUsageBasisPoints.getInt(key);
        return !this.inventoryUsageBasisPoints.containsKey(key) ? OptionalInt.empty() : OptionalInt.of(basisPoints);
    }

    /**
     * Looks up every cycle containing one material. Its inventory usage percentage remains a plan-wide value and is
     * not assigned to an individual cycle.
     *
     * @param key material shown by the confirmation table
     * @return immutable contributions sorted by cycle display ordinal
     */
    public ObjectList<TrinityCraftingCycleMaterialContribution> contributionsFor(AEKey key) {
        return this.contributionsByKey.getOrDefault(key, ObjectList.of());
    }

    private static Object2IntMap<AEKey> copyInventoryUsage(Object2IntMap<AEKey> source) {
        Object2IntLinkedOpenHashMap<AEKey> copied = new Object2IntLinkedOpenHashMap<>(source.size());
        Object2IntMaps.fastForEach(source, entry -> {
            int basisPoints = entry.getIntValue();
            if (basisPoints < 0 || basisPoints > MAX_INVENTORY_USAGE_BASIS_POINTS) {
                throw new IllegalArgumentException("Trinity inventory usage must remain within [0%, 100%]");
            }
            copied.put(entry.getKey(), basisPoints);
        });
        return Object2IntMaps.unmodifiable(copied);
    }

    private static ObjectList<TrinityCraftingCycleHeader> copyAndValidateCycles(
                                                                                ObjectList<TrinityCraftingCycleHeader> source) {
        ObjectArrayList<TrinityCraftingCycleHeader> copied = new ObjectArrayList<>(source);
        copied.sort(Comparator.comparingInt(TrinityCraftingCycleHeader::blockIndex));
        IntSet blockIndexes = new IntOpenHashSet();
        for (int index = 0; index < copied.size(); index++) {
            TrinityCraftingCycleHeader cycle = copied.get(index);
            if (!blockIndexes.add(cycle.blockIndex())) {
                throw new IllegalArgumentException("Trinity cycle summary block indexes must be unique");
            }
            if (cycle.displayOrdinal() != index + 1) {
                throw new IllegalArgumentException(
                        "Trinity cycle summary display ordinals must follow sorted block indexes");
            }
        }
        return new ObjectImmutableList<>(copied);
    }

    private static ObjectList<TrinityCraftingCycleMaterialContribution> copyAndValidateContributions(
                                                                                                     ObjectList<TrinityCraftingCycleMaterialContribution> source,
                                                                                                     ObjectList<TrinityCraftingCycleHeader> cycles) {
        Int2ObjectMap<TrinityCraftingCycleHeader> cyclesByBlockIndex = new Int2ObjectOpenHashMap<>();
        cycles.forEach(cycle -> cyclesByBlockIndex.put(cycle.blockIndex(), cycle));
        ObjectArrayList<TrinityCraftingCycleMaterialContribution> copied = new ObjectArrayList<>(source.size());
        ObjectSet<BlockMaterial> seen = new ObjectOpenHashSet<>();
        for (TrinityCraftingCycleMaterialContribution contribution : source) {
            TrinityCraftingCycleHeader cycle = cyclesByBlockIndex.get(contribution.blockIndex());
            if (cycle == null || cycle.displayOrdinal() != contribution.displayOrdinal()) {
                throw new IllegalArgumentException("Trinity cycle contribution must reference an existing cycle");
            }
            if (!seen.add(new BlockMaterial(contribution.blockIndex(), contribution.key()))) {
                throw new IllegalArgumentException(
                        "Trinity cycle summary cannot repeat a material within one cycle");
            }
            copied.add(contribution);
        }
        copied.sort(Comparator.comparingInt(TrinityCraftingCycleMaterialContribution::displayOrdinal));
        return new ObjectImmutableList<>(copied);
    }

    private static Object2ObjectMap<AEKey, ObjectList<TrinityCraftingCycleMaterialContribution>> indexContributions(
                                                                                                                    ObjectList<TrinityCraftingCycleMaterialContribution> contributions) {
        Object2ObjectLinkedOpenHashMap<AEKey, ObjectList<TrinityCraftingCycleMaterialContribution>> mutable = new Object2ObjectLinkedOpenHashMap<>();
        for (TrinityCraftingCycleMaterialContribution contribution : contributions) {
            mutable.computeIfAbsent(contribution.key(), ignored -> new ObjectArrayList<>()).add(contribution);
        }
        mutable.replaceAll((key, values) -> new ObjectImmutableList<>(values));
        return Object2ObjectMaps.unmodifiable(mutable);
    }

    private static ObjectList<TrinityCraftingExactShortage> copyExactShortages(
                                                                               ObjectList<TrinityCraftingExactShortage> source) {
        ObjectArrayList<TrinityCraftingExactShortage> copied = new ObjectArrayList<>(source.size());
        ObjectOpenHashSet<AEKey> keys = new ObjectOpenHashSet<>();
        for (TrinityCraftingExactShortage shortage : source) {
            if (shortage == null || !keys.add(shortage.key())) {
                throw new IllegalArgumentException("Trinity crafting diagnostics cannot repeat an exact shortage");
            }
            copied.add(shortage);
        }
        return new ObjectImmutableList<>(copied);
    }

    private static Object2ObjectMap<AEKey, TrinityCraftingExactShortage> indexExactShortages(
                                                                                             ObjectList<TrinityCraftingExactShortage> shortages) {
        Object2ObjectLinkedOpenHashMap<AEKey, TrinityCraftingExactShortage> indexed = new Object2ObjectLinkedOpenHashMap<>();
        shortages.forEach(shortage -> indexed.put(shortage.key(), shortage));
        return Object2ObjectMaps.unmodifiable(indexed);
    }

    private static ObjectList<TrinityCraftingUnresolvedDemand> copyUnresolvedDemands(
                                                                                     ObjectList<TrinityCraftingUnresolvedDemand> source,
                                                                                     ObjectSet<AEKey> exactShortageKeys) {
        ObjectArrayList<TrinityCraftingUnresolvedDemand> copied = new ObjectArrayList<>(source.size());
        ObjectOpenHashSet<AEKey> keys = new ObjectOpenHashSet<>();
        for (TrinityCraftingUnresolvedDemand unresolved : source) {
            if (unresolved == null || exactShortageKeys.contains(unresolved.key()) || !keys.add(unresolved.key())) {
                throw new IllegalArgumentException(
                        "Trinity crafting diagnostics require disjoint unique unresolved demands");
            }
            copied.add(unresolved);
        }
        return new ObjectImmutableList<>(copied);
    }

    private static Object2ObjectMap<AEKey, TrinityCraftingUnresolvedDemand> indexUnresolvedDemands(
                                                                                                   ObjectList<TrinityCraftingUnresolvedDemand> unresolvedDemands) {
        Object2ObjectLinkedOpenHashMap<AEKey, TrinityCraftingUnresolvedDemand> indexed = new Object2ObjectLinkedOpenHashMap<>();
        unresolvedDemands.forEach(unresolved -> indexed.put(unresolved.key(), unresolved));
        return Object2ObjectMaps.unmodifiable(indexed);
    }

    private static Object2ObjectMap<AEKey, TrinityCraftingExactPlanAmounts> indexExactPlanAmounts(
                                                                                                  ObjectList<TrinityCraftingExactPlanAmounts> amounts) {
        Object2ObjectLinkedOpenHashMap<AEKey, TrinityCraftingExactPlanAmounts> indexed = new Object2ObjectLinkedOpenHashMap<>(amounts.size());
        for (var entry : amounts) {
            if (indexed.put(entry.key(), entry) != null) {
                throw new IllegalArgumentException("Trinity crafting confirmation cannot repeat an exact plan row");
            }
        }
        return Object2ObjectMaps.unmodifiable(indexed);
    }

    private record BlockMaterial(int blockIndex, AEKey key) {}
}
