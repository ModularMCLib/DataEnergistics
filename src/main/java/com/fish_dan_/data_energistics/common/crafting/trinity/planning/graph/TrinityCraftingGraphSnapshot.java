package com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.Comparator;

/**
 * Atomically published, read-only derivation of every crafting transition visible on one grid revision.
 *
 * <p>
 * The snapshot contains value objects only. It is safe to hand to planner threads because it never retains a grid,
 * level, block entity, provider, decoded pattern implementation, or registry lookup.
 * </p>
 */
public final class TrinityCraftingGraphSnapshot {

    private final long revision;
    private final ObjectList<TrinityCraftingGraphPattern> patterns;
    private final ObjectList<AEKey> keys;
    private final Object2ObjectMap<AEKey, ObjectList<TrinityCraftingGraphPattern>> patternsByOutput;
    private final Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> patternsByOutputItem;
    private final Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> captureProducersByItem;
    private final Object2ObjectMap<Item, ObjectList<AEItemKey>> captureKeysByItem;
    private final Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks;

    /**
     * Builds a deterministic graph and rejects duplicate semantic identities.
     *
     * @param revision settled planning-model revision captured for the complete graph
     * @param patterns immutable pattern values captured for that revision
     */
    public TrinityCraftingGraphSnapshot(long revision, ObjectList<TrinityCraftingGraphPattern> patterns) {
        this(revision, patterns, FastUtilCollections.mapOf());
    }

    /** Captures immutable per-pattern fallback evidence separately from the graph's executable transitions. */
    public TrinityCraftingGraphSnapshot(long revision, ObjectList<TrinityCraftingGraphPattern> patterns,
                                        Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks) {
        if (revision < 0L) {
            throw new IllegalArgumentException("A Trinity crafting graph revision cannot be negative");
        }
        ObjectArrayList<TrinityCraftingGraphPattern> sortedPatterns = new ObjectArrayList<>(patterns);
        sortedPatterns.sort(Comparator.comparing(TrinityCraftingGraphPattern::identity));
        for (int index = 1; index < sortedPatterns.size(); index++) {
            if (sortedPatterns.get(index - 1).identity().equals(sortedPatterns.get(index).identity())) {
                throw new IllegalArgumentException(
                        "A Trinity crafting graph cannot contain duplicate pattern identity " + sortedPatterns.get(index).identity());
            }
        }

        this.revision = revision;
        // These builders are owned only by this constructor; wrapping them needs no second collection copy.
        this.patterns = ObjectLists.unmodifiable(sortedPatterns);
        if (reusableInputFallbacks.isEmpty()) {
            this.reusableInputFallbacks = FastUtilCollections.mapOf();
        } else {
            Object2ObjectLinkedOpenHashMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> fallbacks = new Object2ObjectLinkedOpenHashMap<>(reusableInputFallbacks.size());
            for (TrinityCraftingGraphPattern pattern : sortedPatterns) {
                TrinityPlanningDiagnostic diagnostic = reusableInputFallbacks.get(pattern.identity());
                if (diagnostic != null) fallbacks.put(pattern.identity(), diagnostic);
            }
            if (fallbacks.size() != reusableInputFallbacks.size()) {
                throw new IllegalArgumentException("Reusable input fallback must identify a pattern present in the graph");
            }
            this.reusableInputFallbacks = Object2ObjectMaps.unmodifiable(fallbacks);
        }

        ObjectLinkedOpenHashSet<AEKey> encounteredKeys = new ObjectLinkedOpenHashSet<>();
        Object2ObjectMap<AEKey, ObjectList<TrinityCraftingGraphPattern>> producerIndex = new Object2ObjectLinkedOpenHashMap<>();
        Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> itemProducerIndex = new Object2ObjectLinkedOpenHashMap<>();
        for (TrinityCraftingGraphPattern pattern : this.patterns) {
            if (pattern.reusableBindings().isEmpty()) {
                for (TrinityPatternPublicationSignature.Input input : pattern.inputs()) {
                    for (TrinityPatternPublicationSignature.Alternative alternative : input.alternatives()) {
                        encounteredKeys.add(alternative.stack().what());
                        if (alternative.remainingKey() != null) {
                            encounteredKeys.add(alternative.remainingKey());
                            addProducer(producerIndex, alternative.remainingKey(), pattern);
                        }
                    }
                }
            } else {
                for (ObjectList<TrinityBoundPatternInput> assignment : pattern.reusableBindings()) {
                    for (TrinityBoundPatternInput binding : assignment) {
                        encounteredKeys.add(binding.template().what());
                        if (binding.remainingKey() != null && !binding.retainsInput()) {
                            encounteredKeys.add(binding.remainingKey());
                            addProducer(producerIndex, binding.remainingKey(), pattern);
                        }
                        for (GenericStack byproduct : binding.byproducts()) {
                            encounteredKeys.add(byproduct.what());
                            addProducer(producerIndex, byproduct.what(), pattern);
                        }
                    }
                }
            }
            for (GenericStack output : pattern.outputs()) {
                encounteredKeys.add(output.what());
                addProducer(producerIndex, output.what(), pattern);
                if (output.what() instanceof AEItemKey itemOutput) {
                    addProducer(itemProducerIndex, itemOutput.getItem(), pattern);
                }
            }
        }

        producerIndex.replaceAll((key, producers) -> ObjectLists.unmodifiable(producers));
        this.keys = new ObjectImmutableList<>(encounteredKeys);
        this.patternsByOutput = Object2ObjectMaps.unmodifiable(producerIndex);
        itemProducerIndex.replaceAll((item, producers) -> ObjectLists.unmodifiable(producers));
        this.patternsByOutputItem = Object2ObjectMaps.unmodifiable(itemProducerIndex);
        // Reuse the exact producer list until two physical keys for the same item actually need a union.
        Object2ObjectLinkedOpenHashMap<Item, ObjectList<TrinityCraftingGraphPattern>> captureIndex = new Object2ObjectLinkedOpenHashMap<>();
        Object2ObjectLinkedOpenHashMap<Item, ObjectLinkedOpenHashSet<TrinityCraftingGraphPattern>> unions = new Object2ObjectLinkedOpenHashMap<>();
        producerIndex.forEach((key, producers) -> {
            if (key instanceof AEItemKey item) {
                var first = captureIndex.putIfAbsent(item.getItem(), producers);
                if (first != null) {
                    unions.computeIfAbsent(item.getItem(), ignored -> new ObjectLinkedOpenHashSet<>(first)).addAll(producers);
                }
            }
        });
        unions.forEach((item, producers) -> captureIndex.put(item, new ObjectImmutableList<>(producers)));
        this.captureProducersByItem = Object2ObjectMaps.unmodifiable(captureIndex);
        // encounteredKeys already deduplicated physical keys in publication order.
        Object2ObjectMap<Item, ObjectList<AEItemKey>> itemKeys = new Object2ObjectLinkedOpenHashMap<>();
        for (AEKey key : this.keys) {
            if (key instanceof AEItemKey item) {
                itemKeys.computeIfAbsent(item.getItem(), ignored -> new ObjectArrayList<>(1)).add(item);
            }
        }
        itemKeys.replaceAll((item, candidates) -> ObjectLists.unmodifiable(candidates));
        this.captureKeysByItem = Object2ObjectMaps.unmodifiable(itemKeys);
    }

    private static <K> void addProducer(Object2ObjectMap<K, ObjectList<TrinityCraftingGraphPattern>> index,
                                        K key, TrinityCraftingGraphPattern pattern) {
        // Unique patterns are processed in identity order, so repeated outputs can only repeat the last entry.
        var producers = index.computeIfAbsent(key, ignored -> new ObjectArrayList<>(1));
        if (producers.isEmpty() || producers.get(producers.size() - 1) != pattern) {
            producers.add(pattern);
        }
    }

    /**
     * @return planning-model revision represented by every value in this snapshot
     */
    public long revision() {
        return this.revision;
    }

    /**
     * @return patterns sorted by stable full semantic identity
     */
    public ObjectList<TrinityCraftingGraphPattern> patterns() {
        return this.patterns;
    }

    /** Returns immutable evidence for patterns whose reusable model was discarded in favor of original semantics. */
    public Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks() {
        return this.reusableInputFallbacks;
    }

    /**
     * @return every input or output key in deterministic first-semantic-occurrence order
     */
    public ObjectList<AEKey> keys() {
        return this.keys;
    }

    /**
     * Resolves all transitions that produce a key, including transitions where it is a byproduct.
     *
     * @param key requested graph node
     * @return immutable identity-sorted producer list
     */
    public ObjectList<TrinityCraftingGraphPattern> patternsProducing(AEKey key) {
        return this.patternsByOutput.getOrDefault(key, ObjectList.of());
    }

    /**
     * Conservative producer candidates for request capture, including published remainders and byproducts.
     * Sharing an item type selects candidates only; live ingredient validation must still prove component matches.
     * The immutable index is built once with this publication and is safe on both capture and planner threads.
     */
    public ObjectList<TrinityCraftingGraphPattern> captureProducersForItem(Item item) {
        return this.captureProducersByItem.getOrDefault(item, ObjectList.of());
    }

    /** Complete component candidate pool for one item, indexed once per immutable publication. */
    public ObjectList<AEItemKey> captureKeysForItem(Item item) {
        return this.captureKeysByItem.getOrDefault(item, ObjectList.of());
    }

    /** Returns the target-specific accounting policy derived from this complete graph. */
    public TrinitySameItemPolicy sameItemPolicy(AEKey target) {
        return TrinitySameItemPolicy.fromGraph(this, target);
    }

    /**
     * Derives the complete reverse-reachable hypergraph for one requested output.
     *
     * <p>
     * Every producer route and every legal input alternative remains present. Patterns unrelated to the requested
     * output are excluded before binding expansion and SCC analysis, so planning work follows the request graph
     * instead of the size of the whole grid catalog. Server-lifetime callers cache this pure derivation in the shared
     * bounded computation cache.
     * </p>
     *
     * @param target requested output key
     * @return immutable target-reachable snapshot with the same publication revision
     */
    public TrinityCraftingGraphSnapshot reachableSubgraph(AEKey target) {
        TrinitySameItemPolicy sameItemPolicy = sameItemPolicy(target);
        ObjectArrayFIFOQueue<AEKey> pending = new ObjectArrayFIFOQueue<>();
        var visitedKeys = new ObjectOpenHashSet<AEKey>();
        var expandedDomains = new ObjectOpenHashSet<AEKey>();
        // Both producer indexes point to the same unique pattern instances owned by this snapshot.
        var reachablePatterns = new ReferenceOpenHashSet<TrinityCraftingGraphPattern>();
        visitedKeys.add(target);
        pending.enqueue(target);
        while (!pending.isEmpty()) {
            AEKey required = pending.dequeue();
            ObjectList<TrinityCraftingGraphPattern> producers = patternsProducing(required);
            if (sameItemPolicy.allowsSameItem(required) && expandedDomains.add(sameItemPolicy.normalizeKey(required))) {
                // reachablePatterns deduplicates exact and equivalent producers.
                producers = new ObjectArrayList<>(producers);
                var logical = sameItemPolicy.normalizeKey(required);
                for (var entry : this.patternsByOutputItem.entrySet()) {
                    if (sameItemPolicy.normalizeKey(AEItemKey.of(entry.getKey())).equals(logical)) producers.addAll(entry.getValue());
                }
            }
            for (TrinityCraftingGraphPattern pattern : producers) {
                if (!reachablePatterns.add(pattern)) {
                    continue;
                }
                if (pattern.reusableBindings().isEmpty()) {
                    for (TrinityPatternPublicationSignature.Input input : pattern.inputs()) {
                        for (TrinityPatternPublicationSignature.Alternative alternative : input.alternatives()) {
                            AEKey inputKey = alternative.stack().what();
                            if (visitedKeys.add(inputKey)) pending.enqueue(inputKey);
                        }
                    }
                } else {
                    for (ObjectList<TrinityBoundPatternInput> assignment : pattern.reusableBindings()) {
                        for (TrinityBoundPatternInput binding : assignment) {
                            AEKey inputKey = binding.template().what();
                            if (visitedKeys.add(inputKey)) pending.enqueue(inputKey);
                        }
                    }
                }
            }
        }
        if (reachablePatterns.size() == this.patterns.size()) {
            return this;
        }
        Object2ObjectLinkedOpenHashMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reachableFallbacks = new Object2ObjectLinkedOpenHashMap<>();
        if (!this.reusableInputFallbacks.isEmpty()) {
            for (TrinityCraftingGraphPattern pattern : reachablePatterns) {
                TrinityPlanningDiagnostic fallback = this.reusableInputFallbacks.get(pattern.identity());
                if (fallback != null) reachableFallbacks.put(pattern.identity(), fallback);
            }
        }
        // A dense closure can preserve publication order with at most two visits per selected pattern.
        var selected = new ObjectArrayList<TrinityCraftingGraphPattern>(reachablePatterns.size());
        if (reachablePatterns.size() >= this.patterns.size() - reachablePatterns.size()) {
            for (var pattern : this.patterns) {
                if (reachablePatterns.contains(pattern)) selected.add(pattern);
            }
        } else {
            selected.addAll(reachablePatterns);
        }
        return new TrinityCraftingGraphSnapshot(this.revision, selected, reachableFallbacks);
    }
}
