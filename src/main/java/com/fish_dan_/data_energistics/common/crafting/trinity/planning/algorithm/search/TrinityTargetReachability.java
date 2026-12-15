package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;

/** Searches the component DAG and the producer graph without mutating demand or reserving stock. */
public final class TrinityTargetReachability {

    // Bound to one compiled topology. Races can replace a hint, never the worker's inventory or decision.
    private final TrinityCraftingTopology topology;
    private final ObjectList<TrinityPatternVariant> variants;
    private volatile @Nullable SourceRequirements previous;

    public TrinityTargetReachability(TrinityCraftingTopology topology, ObjectList<TrinityPatternVariant> variants) {
        this.topology = topology;
        this.variants = variants;
    }

    private record SourceRequirements(AEKey target, Object2ObjectOpenHashMap<AEKey, BigInteger> thresholds) {

        boolean satisfiedBy(AEKey output, TrinityPlanningInventory inventory) {
            if (!target.equals(output)) return false;
            for (var requirement : thresholds.object2ObjectEntrySet()) {
                if (!inventory.covers(requirement.getKey(), requirement.getValue())) return false;
            }
            return true;
        }
    }

    /** Walks predecessor edges from a valid target component. Dense component IDs enter the queue at most once. */
    public static boolean hasReachableCycle(TrinityCraftingTopology topology, int targetComponent) {
        var components = topology.components();
        var target = components.get(targetComponent);
        if (target.cyclic()) return true;
        if (target.predecessorIndexes().isEmpty()) return false;
        boolean[] visited = new boolean[components.size()];
        int[] pending = new int[components.size()];
        visited[targetComponent] = true;
        pending[0] = targetComponent;
        int tail = 1;
        for (int head = 0; head < tail; head++) {
            var predecessors = components.get(pending[head]).predecessorIndexes();
            for (int i = 0; i < predecessors.size(); i++) {
                int predecessor = predecessors.getInt(i);
                if (visited[predecessor]) continue;
                if (components.get(predecessor).cyclic()) return true;
                visited[predecessor] = true;
                pending[tail++] = predecessor;
            }
        }
        return false;
    }

    /**
     * Proves a net-new target unreachable even with unlimited leaf inputs. A key with a runnable producer is
     * treated as unlimited, and inputs keep their initial stock throughout the scan. If even this relaxation
     * cannot fire any producer of new target units, no executable order can deliver them.
     *
     * @return true only after the scan has exhausted every potentially runnable producer
     */
    public boolean provesTargetUnreachable(
                                           TrinityPlanningInventory inventory,
                                           AEKey target,
                                           TrinityPlanningControl control, boolean rememberSources) {
        if (!topology.variantsByOutputKey().containsKey(target)) {
            return false;
        }

        var hint = this.previous;
        if (hint != null && hint.satisfiedBy(target, inventory)) return false;
        // Only the recipe thresholds which allowed us to omit an edge matter. With all of them
        // still covered, the relaxed scan can only gain runnable producers. The actual solver
        // must still account for quantities, consumption, seed retention and execution order.
        var thresholds = rememberSources ? new Object2ObjectOpenHashMap<AEKey, BigInteger>() : null;
        var waitingForInput = new Object2ObjectOpenHashMap<AEKey, IntArrayList>(topology.variantsByOutputKey().size());
        int[] unavailableInputs = new int[variants.size()];
        IntArrayList runnable = new IntArrayList(variants.size());
        for (int index = 0; index < variants.size(); index++) {
            if (control.cancellationRequested() || control.deadlineExceeded()) {
                return false;
            }
            for (var requirement : variants.get(index).inputs().object2ObjectEntrySet()) {
                AEKey input = requirement.getKey();
                if (!topology.variantsByOutputKey().containsKey(input)) continue;
                if (!inventory.covers(input, requirement.getValue())) {
                    waitingForInput.computeIfAbsent(input, ignored -> new IntArrayList(1)).add(index);
                    unavailableInputs[index]++;
                } else if (thresholds != null) {
                    thresholds.merge(input, requirement.getValue(), BigInteger::max);
                }
            }
            if (unavailableInputs[index] == 0) {
                runnable.add(index);
            }
        }

        for (int next = 0; next < runnable.size(); next++) {
            if (control.cancellationRequested() || control.deadlineExceeded()) {
                return false;
            }
            TrinityPatternVariant variant = variants.get(runnable.getInt(next));
            var produced = variant.netChange().get(target);
            if (produced != null && produced.signum() > 0) {
                if (thresholds != null) this.previous = new SourceRequirements(target, thresholds);
                return false;
            }
            for (AEKey output : variant.outputs().keySet()) {
                IntArrayList consumers = waitingForInput.remove(output);
                if (consumers == null) continue;
                for (int index = 0; index < consumers.size(); index++) {
                    int consumer = consumers.getInt(index);
                    if (--unavailableInputs[consumer] == 0) {
                        runnable.add(consumer);
                    }
                }
            }
        }
        return !control.cancellationRequested() && !control.deadlineExceeded();
    }
}
