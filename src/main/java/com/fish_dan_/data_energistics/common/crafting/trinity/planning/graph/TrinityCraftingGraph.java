package com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.search.TrinityPatternReachability;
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
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Atomically published, read-only derivation of every crafting transition visible on one grid revision.
 *
 * <p>
 * The graph contains value objects only. It is safe to hand to planner threads because it never retains a grid,
 * level, block entity, provider, decoded pattern implementation, or registry lookup.
 * </p>
 */
public final class TrinityCraftingGraph {

    private final long revision;
    private final boolean flexible;
    private final boolean lifetimeRules;
    private volatile @Nullable Selection lastSelection;

    // Never retain another large graph just for this shortcut. Concurrent misses can compute the same pure result.
    private record Selection(AEKey target, WeakReference<TrinityCraftingGraph> graph) {}

    private final ObjectList<TrinityCraftingGraphPattern> patterns;
    private final ObjectList<AEKey> keys;
    private final Object2ObjectMap<AEKey, ObjectList<TrinityCraftingGraphPattern>> patternsByOutput;
    private final Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> patternsByOutputItem;
    private volatile @Nullable CaptureIndex captureIndex;

    private record CaptureIndex(Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> producers,
                                Object2ObjectMap<Item, ObjectList<AEItemKey>> keys) {}

    private final Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks;

    /**
     * Builds a deterministic graph and rejects duplicate semantic identities.
     *
     * @param revision settled planning-model revision captured for the complete graph
     * @param patterns immutable pattern values captured for that revision
     */
    public TrinityCraftingGraph(long revision, ObjectCollection<TrinityCraftingGraphPattern> patterns) {
        this(revision, patterns, FastUtilCollections.mapOf());
    }

    /** Captures immutable per-pattern fallback evidence separately from the graph's executable transitions. */
    public TrinityCraftingGraph(long revision, ObjectCollection<TrinityCraftingGraphPattern> patterns,
                                Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks) {
        if (revision < 0L) {
            throw new IllegalArgumentException("A Trinity crafting graph revision cannot be negative");
        }
        var sortedPatterns = patterns.toArray(TrinityCraftingGraphPattern[]::new);
        Arrays.sort(sortedPatterns, Comparator.comparing(TrinityCraftingGraphPattern::identity));
        boolean hasRules = false;
        for (int index = 0; index < sortedPatterns.length; index++) {
            var pattern = sortedPatterns[index];
            if (!hasRules && TrinitySameItemPolicy.hasMatchingRules(pattern)) hasRules = true;
            if (index > 0 && sortedPatterns[index - 1].identity().equals(pattern.identity())) {
                throw new IllegalArgumentException(
                        "A Trinity crafting graph cannot contain duplicate pattern identity " + pattern.identity());
            }
        }

        this.revision = revision;
        // These builders are owned only by this constructor; wrapping them needs no second collection copy.
        this.patterns = new ObjectImmutableList<>(sortedPatterns);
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

        ObjectLinkedOpenHashSet<AEKey> encounteredKeys = new ObjectLinkedOpenHashSet<>(patterns.size());
        Object2ObjectMap<AEKey, ObjectList<TrinityCraftingGraphPattern>> producerIndex = new Object2ObjectLinkedOpenHashMap<>(patterns.size());
        Object2ObjectMap<Item, ObjectList<TrinityCraftingGraphPattern>> itemProducerIndex = new Object2ObjectLinkedOpenHashMap<>();
        boolean hasLifetimeRules = false;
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
                        if (binding.lifetimeRule() != null) hasLifetimeRules = true;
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
                if (hasRules && output.what() instanceof AEItemKey itemOutput) {
                    addProducer(itemProducerIndex, itemOutput.getItem(), pattern);
                }
            }
        }

        this.flexible = hasRules;
        this.lifetimeRules = hasLifetimeRules;
        producerIndex.replaceAll((key, producers) -> ObjectLists.unmodifiable(producers));
        this.keys = new ObjectImmutableList<>(encounteredKeys);
        this.patternsByOutput = Object2ObjectMaps.unmodifiable(producerIndex);
        itemProducerIndex.replaceAll((item, producers) -> ObjectLists.unmodifiable(producers));
        this.patternsByOutputItem = Object2ObjectMaps.unmodifiable(itemProducerIndex);
    }

    // Only live capture needs the per-item indexes. Material-only subgraphs never pay for them.
    private CaptureIndex captureIndex() {
        var current = this.captureIndex;
        if (current != null) return current;
        // Reuse the exact producer list until two physical keys for the same item actually need a union.
        Object2ObjectLinkedOpenHashMap<Item, ObjectList<TrinityCraftingGraphPattern>> captureIndex = new Object2ObjectLinkedOpenHashMap<>();
        Object2ObjectLinkedOpenHashMap<Item, ObjectLinkedOpenHashSet<TrinityCraftingGraphPattern>> unions = new Object2ObjectLinkedOpenHashMap<>();
        this.patternsByOutput.forEach((key, producers) -> {
            if (key instanceof AEItemKey item) {
                var first = captureIndex.putIfAbsent(item.getItem(), producers);
                if (first != null) {
                    unions.computeIfAbsent(item.getItem(), ignored -> new ObjectLinkedOpenHashSet<>(first)).addAll(producers);
                }
            }
        });
        unions.forEach((item, producers) -> captureIndex.put(item, new ObjectImmutableList<>(producers)));
        // encounteredKeys already deduplicated physical keys in publication order.
        Object2ObjectMap<Item, ObjectList<AEItemKey>> itemKeys = new Object2ObjectLinkedOpenHashMap<>();
        for (AEKey key : this.keys) {
            if (key instanceof AEItemKey item) {
                itemKeys.computeIfAbsent(item.getItem(), ignored -> new ObjectArrayList<>(1)).add(item);
            }
        }
        itemKeys.replaceAll((item, candidates) -> ObjectLists.unmodifiable(candidates));
        var built = new CaptureIndex(captureIndex, itemKeys);
        this.captureIndex = built;
        return built;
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
     * @return planning-model revision represented by every value in this graph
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
     * The immutable index is published on first use. A concurrent miss can independently derive the same values.
     */
    public ObjectList<TrinityCraftingGraphPattern> captureProducersForItem(Item item) {
        return captureIndex().producers().getOrDefault(item, ObjectList.of());
    }

    /** Complete component candidate pool for one item, indexed once per immutable publication. */
    public ObjectList<AEItemKey> captureKeysForItem(Item item) {
        return captureIndex().keys().getOrDefault(item, ObjectList.of());
    }

    /** True when at least one reachable binding needs the separate tool durability budget. */
    public boolean hasLifetimeRules() {
        return this.lifetimeRules;
    }

    /** Flexible aliases can change when the requested output changes. */
    public boolean hasMatchingRules() {
        return this.flexible;
    }

    /** Returns the target-specific accounting policy derived from this complete graph. */
    public TrinitySameItemPolicy sameItemPolicy(AEKey target) {
        return this.flexible ? TrinitySameItemPolicy.fromGraph(this, target) : TrinitySameItemPolicy.empty();
    }

    /**
     * Equal exact producer lists start the same reverse search, including all byproducts and alternatives.
     * A sibling output with additional producers or a flexible domain must keep its own root.
     */
    public AEKey reachabilityKey(AEKey target) {
        if (this.flexible) return target;
        var roots = patternsProducing(target);
        if (roots.isEmpty()) return target;
        for (var output : roots.getFirst().outputs()) {
            var candidate = output.what();
            if (candidate.equals(target)) return target;
            if (patternsProducing(candidate).equals(roots)) return candidate;
        }
        return target;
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
     * @return immutable target-reachable graph with the same publication revision
     */
    public TrinityCraftingGraph reachableSubgraph(AEKey target) {
        // Tags and matching rules can change independently of this publication.
        if (this.flexible) return select(target);
        var previous = this.lastSelection;
        var root = reachabilityKey(target);
        if (previous != null && previous.target().equals(root)) {
            var graph = previous.graph().get();
            if (graph != null) return graph;
        }
        var graph = select(target);
        var selection = new Selection(root, new WeakReference<>(graph));
        graph.lastSelection = selection;
        if (graph != this) this.lastSelection = selection;
        return graph;
    }

    private TrinityCraftingGraph select(AEKey target) {
        var reachablePatterns = TrinityPatternReachability.find(target, sameItemPolicy(target),
                this.patternsByOutput, this.patternsByOutputItem);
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
        return new TrinityCraftingGraph(this.revision, selected, reachableFallbacks);
    }
}
