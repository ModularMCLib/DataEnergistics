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

import java.util.Collections;

/** Adds a fresh sink to an exact upstream closure. An edge back into the old graph requires full analysis. */
public final class TrinityTerminalExtension {

    private TrinityTerminalExtension() {}

    /** The caller matched every other publication and excluded flexible rules. Unsupported shapes return null. */
    public static @Nullable TrinityCompiledGraph extend(TrinityCompiledGraph base, TrinityCraftingGraph graph,
                                                        AEKey target, TrinityPatternVariant terminal) {
        var old = base.topology();
        if (old.componentByKey().containsKey(target) || terminal.outputs().size() != 1 ||
                !terminal.outputs().containsKey(target) || !terminal.dependencyOutputs().containsKey(target) ||
                graph.keys().size() != base.relevantInventoryKeys().size() + 1)
            return null;
        var parents = new IntAVLTreeSet();
        for (var key : terminal.inputs().keySet()) {
            int parent = old.componentByKey().getOrDefault(key, -1);
            if (parent < 0) return null;
            parents.add(parent);
        }
        // No old variant can have the fresh output, so its transition cannot collide during compaction.
        var variants = new ObjectArrayList<>(base.variants());
        int insertion = Collections.binarySearch(variants, terminal);
        if (insertion >= 0) return null;
        variants.add(-insertion - 1, terminal);
        var components = new ObjectArrayList<>(old.components());
        int index = components.size();
        for (int parent : parents) {
            var component = components.get(parent);
            components.set(parent, new TrinityStronglyConnectedComponent(parent, component.keys(), component.cyclic(),
                    component.cycleVariants(), component.predecessorIndexes(), append(component.successorIndexes(), index)));
        }
        components.add(new TrinityStronglyConnectedComponent(index, ObjectList.of(target), false,
                ObjectList.of(), new IntImmutableList(parents), IntList.of()));
        var mapping = new Object2IntLinkedOpenHashMap<>(old.componentByKey());
        mapping.put(target, index);
        var outputs = new Int2ObjectLinkedOpenHashMap<>(old.variantsByOutputComponent());
        var producers = new Object2ObjectLinkedOpenHashMap<>(old.variantsByOutputKey());
        var last = ObjectList.of(terminal);
        outputs.put(index, last);
        producers.put(target, last);
        var topology = new TrinityCraftingTopology(components, mapping, append(old.topologicalOrder(), index),
                append(old.positions(), index), outputs, producers, old.cyclicOwnerByVariant());
        var identities = graph.patterns().stream().map(TrinityCraftingGraphPattern::identity).collect(ObjectArrayList.toList());
        var transitions = FastUtilCollections.immutableList(variants);
        return new TrinityCompiledGraph(target, identities, base.expandedVariantCount() + 1, transitions,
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
