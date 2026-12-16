package com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.search;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;

import appeng.api.stacks.AEKey;

import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceSet;

/** Reverse search over a single publication, before binding expansion and topology analysis. */
public final class TrinityPatternReachability {

    private final ObjectArrayFIFOQueue<AEKey> pending = new ObjectArrayFIFOQueue<>();
    private final ObjectOpenHashSet<AEKey> visited = new ObjectOpenHashSet<>();
    private final ReferenceSet<TrinityCraftingGraphPattern> patterns = new ReferenceOpenHashSet<>();

    private TrinityPatternReachability() {}

    /** Both indexes must share pattern instances. Returns a caller-owned identity set without changing either index. */
    public static ReferenceSet<TrinityCraftingGraphPattern> find(
                                                                 AEKey target, TrinitySameItemPolicy policy,
                                                                 Object2ObjectMap<AEKey, ObjectList<TrinityCraftingGraphPattern>> exact,
                                                                 Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> declaredOutputs) {
        var search = new TrinityPatternReachability();
        search.enqueue(target);
        Object2ObjectMap<AEKey, ObjectList<Item>> domains = null;
        while (!search.pending.isEmpty()) {
            AEKey key = search.pending.dequeue();
            // Every physical key may have distinct tool remainders or byproducts, even in a visited domain.
            search.visit(exact.getOrDefault(key, ObjectList.of()));
            if (!policy.allowsSameItem(key)) continue;
            if (domains == null) domains = indexDomains(policy, declaredOutputs);
            var members = domains.remove(policy.normalizeKey(key));
            if (members != null) {
                for (var member : members) search.visit(declaredOutputs.get(member));
            }
        }
        return search.patterns;
    }

    private static Object2ObjectMap<AEKey, ObjectList<Item>> indexDomains(
                                                                          TrinitySameItemPolicy policy, Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> declaredOutputs) {
        var domains = new Object2ObjectOpenHashMap<AEKey, ObjectList<Item>>(policy.representatives().size());
        policy.forEachMember((item, representative) -> {
            if (declaredOutputs.containsKey(item)) {
                domains.computeIfAbsent(representative, ignored -> new ObjectArrayList<>(1)).add(item);
            }
        });
        return domains;
    }

    private void visit(ObjectList<TrinityCraftingGraphPattern> producers) {
        for (var pattern : producers) {
            if (!this.patterns.add(pattern)) continue;
            if (pattern.reusableBindings().isEmpty()) {
                for (var input : pattern.inputs()) {
                    for (var alternative : input.alternatives()) enqueue(alternative.stack().what());
                }
            } else {
                for (var assignment : pattern.reusableBindings()) {
                    for (var binding : assignment) enqueue(binding.template().what());
                }
            }
        }
    }

    private void enqueue(AEKey key) {
        if (this.visited.add(key)) this.pending.enqueue(key);
    }
}
