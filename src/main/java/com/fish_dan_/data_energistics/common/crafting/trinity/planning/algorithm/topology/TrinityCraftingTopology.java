package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/**
 * Deterministic Tarjan partition and condensation DAG for one immutable variant graph.
 *
 * @param components                stable components
 * @param componentByKey            exact key-to-component lookup
 * @param topologicalOrder          input-to-output condensation order
 * @param positions                 inverse lookup from dense component index to its schedule position
 * @param variantsByOutputComponent explicit transition ownership for every output-side component
 * @param variantsByOutputKey       exact pre-sorted producer index for reverse demand propagation
 * @param cyclicOwnerByVariant      unique cyclic component that owns a transition with internal feedback
 */
public record TrinityCraftingTopology(
                                      ObjectList<TrinityStronglyConnectedComponent> components,
                                      Object2IntMap<AEKey> componentByKey,
                                      IntList topologicalOrder,
                                      IntImmutableList positions,
                                      Int2ObjectMap<ObjectList<TrinityPatternVariant>> variantsByOutputComponent,
                                      Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> variantsByOutputKey,
                                      Object2IntMap<TrinityPatternVariant> cyclicOwnerByVariant) {

    /** Missing boundary keys have no position and precede all scheduled components. */
    public int position(int component) {
        return component < 0 ? -1 : positions.getInt(component);
    }

    /**
     * Takes ownership of the analyzer's private indexes. Producer lists are already immutable and sorted.
     * The analyzer must not retain mutable references to the indexes after this handoff.
     */
    public TrinityCraftingTopology {
        if (components.isEmpty() || components.size() != topologicalOrder.size() || positions.size() != components.size()) {
            throw new IllegalArgumentException("A Trinity crafting topology requires complete components and order");
        }
        components = FastUtilCollections.immutableList(components);
        int componentCount = components.size();
        componentByKey = Object2IntMaps.unmodifiable(componentByKey);
        Object2IntMaps.fastForEach(componentByKey, entry -> {
            int index = entry.getIntValue();
            if (index < 0 || index >= componentCount) {
                throw new IllegalArgumentException("A Trinity topology key must map to a valid component");
            }
        });
        for (TrinityStronglyConnectedComponent component : components) {
            if (component.index() >= components.size()) {
                throw new IllegalArgumentException("A Trinity topology component index is invalid");
            }
            for (AEKey key : component.keys()) {
                if (componentByKey.getOrDefault(key, -1) != component.index()) {
                    throw new IllegalArgumentException("A Trinity topology must map every component key exactly");
                }
            }
        }
        Int2ObjectMaps.fastForEach(variantsByOutputComponent, entry -> {
            int index = entry.getIntKey();
            if (index < 0 || index >= componentCount) {
                throw new IllegalArgumentException("A Trinity output transition index must reference a component");
            }
        });
        variantsByOutputComponent = Int2ObjectMaps.unmodifiable(variantsByOutputComponent);
        for (AEKey key : variantsByOutputKey.keySet()) {
            if (!componentByKey.containsKey(key)) {
                throw new IllegalArgumentException("A Trinity producer index must reference a topology key");
            }
        }
        variantsByOutputKey = Object2ObjectMaps.unmodifiable(variantsByOutputKey);
        // Check membership once per component instead of scanning a large feedback loop for every owner.
        var verified = new ObjectOpenHashSet<TrinityPatternVariant>(cyclicOwnerByVariant.size());
        for (int index = 0; index < componentCount; index++) {
            var component = components.get(index);
            if (!component.cyclic()) continue;
            for (var variant : component.cycleVariants()) {
                if (cyclicOwnerByVariant.getOrDefault(variant, -1) == index) verified.add(variant);
            }
        }
        if (verified.size() != cyclicOwnerByVariant.size()) {
            throw new IllegalArgumentException("A Trinity cyclic transition owner must reference its feedback component");
        }
        cyclicOwnerByVariant = Object2IntMaps.unmodifiable(cyclicOwnerByVariant);
        if (!(topologicalOrder instanceof IntImmutableList)) topologicalOrder = new IntImmutableList(topologicalOrder);
        for (int position = 0; position < topologicalOrder.size(); position++) {
            int index = topologicalOrder.getInt(position);
            if (index < 0 || index >= components.size() || positions.getInt(index) != position) {
                throw new IllegalArgumentException("A Trinity condensation order must contain every component once");
            }
        }
        for (TrinityStronglyConnectedComponent component : components) {
            for (int successor : component.successorIndexes()) {
                if (positions.getInt(component.index()) >= positions.getInt(successor)) {
                    throw new IllegalArgumentException("A Trinity condensation order must be topological");
                }
            }
        }
    }
}
