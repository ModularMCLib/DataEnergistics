package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search.TrinityTargetReachability;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityStronglyConnectedComponent;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntAVLTreeSet;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

/** Extends one exact upstream closure with new leaves and a downstream DAG. Feedback requires full analysis. */
public final class TrinityTerminalExtension {

    private TrinityTerminalExtension() {}

    /** The caller matched every other publication and excluded flexible rules. Unsupported shapes return null. */
    public static @Nullable TrinityCompiledGraph extend(TrinityCompiledGraph base, TrinityCraftingGraph graph,
                                                        AEKey target, ObjectList<TrinityPatternVariant> downstream) {
        var old = base.topology();
        var components = new ObjectArrayList<>(old.components());
        var mapping = new Object2IntLinkedOpenHashMap<>(old.componentByKey());
        var outputs = new Int2ObjectLinkedOpenHashMap<>(old.variantsByOutputComponent());
        var producers = new Object2ObjectLinkedOpenHashMap<>(old.variantsByOutputKey());
        var variants = new ObjectArrayList<>(base.variants());
        // Visit producers before consumers. A fresh, unique output cannot duplicate any old effect.
        for (var variant : downstream) {
            var output = variant.primaryOutput();
            if (variant.outputs().size() != 1 || !variant.dependencyOutputs().containsKey(output) ||
                    mapping.containsKey(output) || graph.patternsProducing(output).size() != 1)
                return null;
            var parents = new IntAVLTreeSet();
            for (var input : variant.inputs().keySet()) {
                int parent = mapping.getOrDefault(input, -1);
                if (parent < 0) {
                    if (!graph.patternsProducing(input).isEmpty()) return null;
                    parent = components.size();
                    components.add(new TrinityStronglyConnectedComponent(parent, ObjectList.of(input), false,
                            ObjectList.of(), IntList.of(), IntList.of()));
                    mapping.put(input, parent);
                    outputs.put(parent, ObjectList.of());
                }
                parents.add(parent);
            }
            int next = components.size();
            for (int parent : parents) {
                var component = components.get(parent);
                components.set(parent, new TrinityStronglyConnectedComponent(parent, component.keys(), component.cyclic(),
                        component.cycleVariants(), component.predecessorIndexes(), append(component.successorIndexes(), next)));
            }
            components.add(new TrinityStronglyConnectedComponent(next, ObjectList.of(output), false,
                    ObjectList.of(), new IntImmutableList(parents), IntList.of()));
            mapping.put(output, next);
            var last = ObjectList.of(variant);
            outputs.put(next, last);
            producers.put(output, last);
            variants.add(variant);
        }
        if (mapping.size() != graph.keys().size() || !mapping.containsKey(target)) return null;
        int index = mapping.getInt(target);
        variants.sort(null);
        var order = new IntArrayList(old.topologicalOrder());
        var positions = new IntArrayList(old.positions());
        for (int i = old.components().size(); i < components.size(); i++) {
            order.add(i);
            positions.add(i);
        }
        var topology = new TrinityCraftingTopology(components, mapping, new IntImmutableList(order),
                new IntImmutableList(positions), outputs, producers, old.cyclicOwnerByVariant());
        var identities = graph.patterns().stream().map(TrinityCraftingGraphPattern::identity).collect(ObjectArrayList.toList());
        var transitions = FastUtilCollections.immutableList(variants);
        return new TrinityCompiledGraph(target, identities, base.expandedVariantCount() + downstream.size(), transitions,
                topology, new TrinityTargetReachability(topology, transitions), index, TrinityTargetReachability.hasReachableCycle(topology, index), graph.keys(), base.sameItemPolicy(),
                FastUtilCollections.mapOf());
    }

    private static IntImmutableList append(IntList values, int index) {
        var result = new IntArrayList(values.size() + 1);
        result.addAll(values);
        result.add(index);
        return new IntImmutableList(result);
    }
}
