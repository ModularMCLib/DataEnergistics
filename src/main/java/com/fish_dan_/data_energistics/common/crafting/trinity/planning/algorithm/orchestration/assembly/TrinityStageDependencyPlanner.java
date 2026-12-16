package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.assembly;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCycleRepeatBlock;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanStage;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityStageBreakdown;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinitySubstage;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayDeque;

/**
 * Derives quantity-proven execution dependencies without turning shared keys or repeat blocks into global barriers.
 *
 * <p>
 * Each initial or produced balance is represented as a stable token lot. A stage depends only on the earlier units
 * whose returned or produced lots it actually needs. Unused initial lots remain available to later stages, so two
 * consumers may run together when the captured initial balance covers both. A scarce catalyst returned by one unit
 * becomes a lot owned by that unit, which preserves the required order for a later consumer without serializing
 * consumers backed by different lots.
 * </p>
 *
 * <p>
 * A compressed repeat block is one allocation unit: its minimum seed is the transient start requirement, its exact
 * negative net change is also reserved, its first stage receives external dependencies, and its last stage is the
 * completion anchor. The repeat cursor remains the sole authority for ordering stages inside the block.
 * </p>
 */
final class TrinityStageDependencyPlanner {

    private TrinityStageDependencyPlanner() {}

    /**
     * Replaces provisional empty dependencies with exact quantity-proven predecessor sets.
     *
     * @param initialInputs initial balances owned by the executable plan
     * @param stages        provisional stages with exact start requirements and net changes
     * @param stageOrder    stable sequential order already verified by the planner
     * @param repeatBlocks  compressed cycle units referenced by the stages
     * @return immutable stages carrying quantity-proven dependencies
     */
    static ObjectList<TrinityPlanStage> plan(
                                             Object2ObjectMap<AEKey, BigInteger> initialInputs,
                                             ObjectList<TrinityPlanStage> stages,
                                             IntList stageOrder,
                                             ObjectList<TrinityCycleRepeatBlock> repeatBlocks, TrinityStageBreakdown timing) {
        long started = timing.start();
        var blocks = indexBlocks(stages, stageOrder, repeatBlocks);
        timing.record(TrinitySubstage.DEP_INDEX, started);
        started = timing.start();
        var dependenciesByEntry = allocateDependencies(initialInputs, stages, blocks);
        timing.record(TrinitySubstage.DEP_ALLOCATE, started);
        started = timing.start();

        ObjectArrayList<TrinityPlanStage> planned = new ObjectArrayList<>(stages.size());
        for (TrinityPlanStage stage : stages) {
            var dependencies = dependenciesByEntry[stage.index()];
            if (dependencies == null) dependencies = IntSets.emptySet();
            if (stage.dependencies().equals(dependencies)) {
                planned.add(stage);
                continue;
            }
            planned.add(new TrinityPlanStage(
                    stage.index(),
                    stage.cycleStage(),
                    dependencies,
                    stage.firings(),
                    stage.requiredAtStart(),
                    stage.netChange()));
        }
        timing.record(TrinitySubstage.DEP_BIND, started);
        return FastUtilCollections.immutableList(planned);
    }

    // Both assembly paths append stages in execution order. Only repeat blocks need a side index.
    private static TrinityCycleRepeatBlock[] indexBlocks(ObjectList<TrinityPlanStage> stages,
                                                         IntList order, ObjectList<TrinityCycleRepeatBlock> repeatBlocks) {
        if (order.size() != stages.size()) throw new IllegalArgumentException("Incomplete Trinity stage order");
        var blocks = new TrinityCycleRepeatBlock[stages.size()];
        for (var block : repeatBlocks) {
            int next = block.stageOrder().getInt(0);
            for (int index : block.stageOrder()) {
                if (index != next++ || index < 0 || index >= stages.size() || blocks[index] != null) {
                    throw new IllegalArgumentException("Trinity repeat stages must be contiguous and unique");
                }
                blocks[index] = block;
            }
        }
        for (int i = 0; i < stages.size(); i++) {
            var stage = stages.get(i);
            if (stage.index() != i || order.getInt(i) != i || stage.cycleStage() != (blocks[i] != null)) {
                throw new IllegalArgumentException("Trinity stages must be in assembly order with matching repeat membership");
            }
        }
        return blocks;
    }

    private static IntSet[] allocateDependencies(Object2ObjectMap<AEKey, BigInteger> initialInputs,
                                                 ObjectList<TrinityPlanStage> stages, TrinityCycleRepeatBlock[] blocks) {
        var balances = new Object2ObjectOpenHashMap<AEKey, ArrayDeque<TokenLot>>(initialInputs.size() + stages.size());
        initialInputs.forEach((key, amount) -> {
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException("Trinity dependency initial balances must be positive");
            }
            balances.computeIfAbsent(key, ignored -> new ArrayDeque<>(1))
                    .addLast(new TokenLot(amount, null));
        });

        var dependencies = new IntSet[stages.size()];
        for (int i = 0; i < stages.size();) {
            var block = blocks[i];
            var stage = stages.get(i);
            var startup = block == null ? stage.requiredAtStart() : block.minimumSeed();
            var delta = block == null ? stage.netChange() : block.netChange();
            int completion = block == null ? i : i + block.stageOrder().size() - 1;
            var unitDependencies = new IntOpenHashSet(startup.size());
            // Reserve the greater of the startup balance and net consumption, once per key.
            for (var entry : startup.object2ObjectEntrySet()) {
                var key = entry.getKey();
                var change = delta.getOrDefault(key, BigInteger.ZERO);
                var required = change.signum() < 0 ? entry.getValue().max(change.negate()) : entry.getValue();
                consumeLots(balances, key, required, unitDependencies);
                var returned = required.add(change);
                if (returned.signum() > 0) {
                    balances.computeIfAbsent(key, ignored -> new ArrayDeque<>(1)).addLast(new TokenLot(returned, completion));
                }
            }
            for (var entry : delta.object2ObjectEntrySet()) {
                var key = entry.getKey();
                if (startup.containsKey(key)) continue;
                var change = entry.getValue();
                if (change.signum() < 0) {
                    consumeLots(balances, key, change.negate(), unitDependencies);
                } else if (change.signum() > 0) {
                    balances.computeIfAbsent(key, ignored -> new ArrayDeque<>(1)).addLast(new TokenLot(change, completion));
                }
            }
            dependencies[i] = unitDependencies;
            i = completion + 1;
        }
        return dependencies;
    }

    private static void consumeLots(
                                    Object2ObjectMap<AEKey, ArrayDeque<TokenLot>> balances,
                                    AEKey key,
                                    BigInteger required,
                                    IntSet dependencies) {
        BigInteger remaining = required;
        var lots = balances.get(key);
        if (lots == null) throw new IllegalStateException("Missing Trinity dependency material");
        while (remaining.signum() > 0) {
            TokenLot lot = lots.pollFirst();
            if (lot == null) {
                throw new IllegalStateException("A validated Trinity execution order lacks a required material balance");
            }
            BigInteger consumed = remaining.min(lot.amount());
            if (lot.sourceStage() != null) {
                dependencies.add(lot.sourceStage().intValue());
            }
            BigInteger leftover = lot.amount().subtract(consumed);
            if (leftover.signum() > 0) {
                lots.addFirst(new TokenLot(leftover, lot.sourceStage()));
            }
            remaining = remaining.subtract(consumed);
        }
    }

    private record TokenLot(BigInteger amount, @Nullable Integer sourceStage) {

        private TokenLot {
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException("A Trinity dependency token lot must be positive");
            }
        }
    }
}
