package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.optimization;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Comparator;

/**
 * Removes target routes that cannot be reached from the captured inventory in an acyclic transition graph.
 *
 */
public final class TrinityAcyclicRoutePruner {

    /**
     * @return stateless event-driven pruner
     */
    public static TrinityAcyclicRoutePruner create() {
        return new TrinityAcyclicRoutePruner();
    }

    /**
     * Retains every and only structurally executable transition that can still contribute to the target.
     * Quantities remain the responsibility of the exact propagator or MIP; this boundary only proves that each
     * retained input key has an inventory-backed production path.
     *
     * @param variants  complete transition set
     * @param target    requested output
     * @param inventory finite/unlimited captured inventory
     * @return stable identity-ordered executable target routes
     */
    public ObjectList<TrinityPatternVariant> retainExecutableTargetRoutes(
                                                                          ObjectList<TrinityPatternVariant> variants,
                                                                          AEKey target,
                                                                          TrinityPlanningInventory inventory) {
        return retainExecutableTargetRoutes(index(variants), target, inventory);
    }

    /** Reuse the compiled producer index for a complete graph. Reduced routes need their own filtered index. */
    public ObjectList<TrinityPatternVariant> retainExecutableTargetRoutes(
                                                                          Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> producers, AEKey target, TrinityPlanningInventory inventory) {
        ObjectList<TrinityPatternVariant> backward = targetReachableVariants(producers, target);
        if (backward.isEmpty()) {
            return ObjectList.of();
        }
        ObjectList<TrinityPatternVariant> executable = forwardExecutableVariants(backward, inventory);
        return executable == backward ? backward : targetReachableVariants(index(executable), target);
    }

    private static ObjectList<TrinityPatternVariant> forwardExecutableVariants(
                                                                               ObjectList<TrinityPatternVariant> variants,
                                                                               TrinityPlanningInventory inventory) {
        ObjectOpenHashSet<AEKey> producibleKeys = new ObjectOpenHashSet<>(inventory.unlimitedKeys());
        inventory.finiteAmounts().forEach((key, amount) -> {
            if (amount.signum() > 0) {
                producibleKeys.add(key);
            }
        });

        int[] missingInputs = new int[variants.size()];
        boolean[] executable = new boolean[variants.size()];
        int reached = 0;
        Object2ObjectOpenHashMap<AEKey, IntArrayList> waitingByInput = new Object2ObjectOpenHashMap<>();
        IntArrayFIFOQueue ready = new IntArrayFIFOQueue();
        for (int index = 0; index < variants.size(); index++) {
            TrinityPatternVariant variant = variants.get(index);
            for (AEKey input : variant.inputs().keySet()) {
                if (!producibleKeys.contains(input)) {
                    missingInputs[index]++;
                    waitingByInput.computeIfAbsent(input, ignored -> new IntArrayList()).add(index);
                }
            }
            if (missingInputs[index] == 0) {
                ready.enqueue(index);
            }
        }

        while (!ready.isEmpty()) {
            int index = ready.dequeueInt();
            if (executable[index]) {
                continue;
            }
            executable[index] = true;
            reached++;
            for (AEKey output : variants.get(index).dependencyOutputs().keySet()) {
                if (!producibleKeys.add(output)) {
                    continue;
                }
                IntArrayList waiting = waitingByInput.remove(output);
                if (waiting == null) {
                    continue;
                }
                for (int consumer : waiting) {
                    missingInputs[consumer]--;
                    if (missingInputs[consumer] == 0) {
                        ready.enqueue(consumer);
                    }
                }
            }
        }

        if (reached == variants.size()) return variants;
        ObjectArrayList<TrinityPatternVariant> retained = new ObjectArrayList<>(reached);
        for (int index = 0; index < variants.size(); index++) {
            if (executable[index]) {
                retained.add(variants.get(index));
            }
        }
        return FastUtilCollections.immutableList(retained);
    }

    private static Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> index(ObjectList<TrinityPatternVariant> variants) {
        var producersByOutput = new Object2ObjectOpenHashMap<AEKey, ObjectList<TrinityPatternVariant>>(variants.size());
        for (TrinityPatternVariant variant : variants) {
            if (variant == null) {
                throw new IllegalArgumentException("A Trinity acyclic graph cannot contain a null variant");
            }
            variant.dependencyOutputs().keySet().forEach(output -> producersByOutput
                    .computeIfAbsent(output, ignored -> new ObjectArrayList<>(1))
                    .add(variant));
        }
        return producersByOutput;
    }

    private static ObjectList<TrinityPatternVariant> targetReachableVariants(
                                                                             Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> producersByOutput, AEKey target) {
        var pending = new ObjectArrayFIFOQueue<AEKey>();
        var visitedKeys = new ObjectOpenHashSet<AEKey>();
        ObjectLinkedOpenHashSet<TrinityPatternVariant> reachable = new ObjectLinkedOpenHashSet<>();
        pending.enqueue(target);
        visitedKeys.add(target);
        while (!pending.isEmpty()) {
            AEKey required = pending.dequeue();
            ObjectList<TrinityPatternVariant> producers = producersByOutput.get(required);
            if (producers == null) {
                continue;
            }
            for (TrinityPatternVariant producer : producers) {
                if (reachable.add(producer)) {
                    for (var input : producer.inputs().keySet()) {
                        if (visitedKeys.add(input)) pending.enqueue(input);
                    }
                }
            }
        }
        ObjectArrayList<TrinityPatternVariant> result = new ObjectArrayList<>(reachable);
        result.sort(Comparator.naturalOrder());
        return FastUtilCollections.immutableList(result);
    }
}
