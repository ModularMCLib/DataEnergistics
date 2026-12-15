package com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.capture;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityBoundPatternInput;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphSnapshot;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.trinity.pattern.RoutedCraftingPatternDetails;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature.Alternative;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature.Input;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AECraftingPattern;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Request-local, server-thread capture of component-bearing crafting ingredients. Recipe display samples are not
 * exhaustive: non-strict component ingredients may also accept real stock and published intermediate outputs.
 * World references remain inside this cursor; the result retains only immutable keys and the original identities.
 */
public final class TrinityRecipeInputCapture {

    private final TrinityCraftingGraphSnapshot graph;
    private final ServerLevel level;
    private final Function<AEKey, ObjectList<IPatternDetails>> patternsFor;
    private final Function<IPatternDetails, Optional<ResourceLocation>> recipeId;
    private final TrinityPlanningControl control;
    private final int limit;
    private final Function<AEItemKey, String> canonicalKey;
    private final Thread owner = Thread.currentThread();
    private final TrinityCraftingGraphSnapshot catalog;
    private final Supplier<ObjectList<AEItemKey>> visibleKeys;
    private @Nullable Iterator<AEItemKey> inventory;
    private Iterator<AEItemKey> graphKeys = ObjectList.<AEItemKey>of().iterator();
    private final ObjectLinkedOpenHashSet<Item> relevantItems = new ObjectLinkedOpenHashSet<>();
    private final Object2ObjectOpenHashMap<Item, Object2ObjectAVLTreeMap<String, AEItemKey>> candidates = new Object2ObjectOpenHashMap<>();
    private final ObjectList<TrinityCraftingGraphPattern> completed = new ObjectArrayList<>();
    private final ObjectList<Input> inputs = new ObjectArrayList<>();
    private final ObjectList<ObjectList<TrinityBoundPatternInput>> bindings = new ObjectArrayList<>();
    private final Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> fallbacks;
    private final ObjectLinkedOpenHashSet<Alternative> alternatives = new ObjectLinkedOpenHashSet<>();
    private IPatternDetails.IInput[] liveInputs = new IPatternDetails.IInput[0];
    private @Nullable AECraftingPattern craftingPattern;
    private @Nullable CraftingRecipe recipe;
    private int[] selected = new int[0];
    private Iterator<AEItemKey> matchingItems = ObjectList.<AEItemKey>of().iterator();
    private boolean indexed;
    private boolean capturingPattern;
    private boolean capturingSlot;
    private boolean graphChanged;
    private int patternIndex;
    private int slot;
    private int templateIndex;
    private @Nullable TrinityAlgorithmResult<TrinityCraftingGraphSnapshot> result;

    /** Shares only exact-key encoding work; candidate membership and recipe validation remain request-local. */
    public TrinityRecipeInputCapture(TrinityCraftingGraphSnapshot graph, TrinityCraftingGraphSnapshot catalog,
                                     ObjectList<AEItemKey> inventory, ServerLevel level,
                                     Function<AEKey, ObjectList<IPatternDetails>> patternsFor,
                                     Function<IPatternDetails, Optional<ResourceLocation>> recipeId,
                                     int limit, TrinityPlanningControl control, Function<AEItemKey, String> canonicalKey) {
        this(graph, catalog, () -> inventory, level, patternsFor, recipeId, limit, control, canonicalKey);
    }

    /** Reads visible keys on the owner thread only when a live recipe actually accepts substitutions. */
    public TrinityRecipeInputCapture(TrinityCraftingGraphSnapshot graph, TrinityCraftingGraphSnapshot catalog,
                                     Supplier<ObjectList<AEItemKey>> visibleKeys, ServerLevel level,
                                     Function<AEKey, ObjectList<IPatternDetails>> patternsFor,
                                     Function<IPatternDetails, Optional<ResourceLocation>> recipeId,
                                     int limit, TrinityPlanningControl control, Function<AEItemKey, String> canonicalKey) {
        if (limit <= 0) throw new IllegalArgumentException("Recipe input capture requires a positive variant limit");
        this.canonicalKey = canonicalKey;
        this.graph = graph;
        this.fallbacks = new Object2ObjectLinkedOpenHashMap<>(graph.reusableInputFallbacks());
        this.catalog = catalog;
        this.visibleKeys = visibleKeys;
        this.level = level;
        this.patternsFor = patternsFor;
        this.recipeId = recipeId;
        this.limit = limit;
        this.control = control;
    }

    /** Returns null when the tick budget expires; callers must discard this cursor if the publication changes. */
    public @Nullable TrinityAlgorithmResult<TrinityCraftingGraphSnapshot> advance(long sliceNanos, LongSupplier nanoClock) {
        if (Thread.currentThread() != this.owner || sliceNanos <= 0) {
            throw new IllegalStateException("Recipe input capture requires its server thread and a positive tick budget");
        }
        long started = nanoClock.getAsLong();
        do {
            if (this.result != null) return this.result;
            if (this.control.cancellationRequested()) return fail(TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED);
            if (this.control.deadlineExceeded()) return fail(TrinityPlanningDiagnosticCode.MIP_TIMEOUT);
            step();
        } while (nanoClock.getAsLong() - started < sliceNanos);
        return this.result;
    }

    private void step() {
        if (this.patternIndex == this.graph.patterns().size()) {
            this.result = TrinityAlgorithmResult.success(this.graphChanged ?
                    new TrinityCraftingGraphSnapshot(this.graph.revision(), this.completed, this.fallbacks) : this.graph);
            return;
        }
        var pattern = this.graph.patterns().get(this.patternIndex);
        if (!this.capturingPattern) {
            this.liveInputs = resolveInputs(pattern);
            if (this.liveInputs.length == 0) {
                finish(pattern);
                return;
            }
            this.capturingPattern = true;
        }
        if (!this.indexed) {
            if (this.inventory == null) {
                for (var candidate : this.graph.patterns()) {
                    for (var input : candidate.inputs()) {
                        for (var alternative : input.alternatives()) {
                            if (alternative.stack().what() instanceof AEItemKey item) this.relevantItems.add(item.getItem());
                        }
                    }
                }
                this.inventory = this.visibleKeys.get().iterator();
                this.graphKeys = this.relevantItems.stream().flatMap(item -> this.catalog.captureKeysForItem(item).stream()).iterator();
            } else if (this.inventory.hasNext()) index(this.inventory.next());
            else if (this.graphKeys.hasNext()) index(this.graphKeys.next());
            else this.indexed = true;
            return;
        }
        if (this.slot == pattern.inputs().size()) {
            if (this.inputs.equals(pattern.inputs())) {
                finish(pattern);
            } else if (this.selected.length == 0) {
                long combinations = 1;
                for (Input input : this.inputs) {
                    combinations *= input.alternatives().size();
                    if (combinations > this.limit) {
                        retainPublished(pattern, TrinityPlanningDiagnosticCode.VARIANT_LIMIT);
                        return;
                    }
                }
                this.selected = new int[this.inputs.size()];
            } else {
                captureBinding(pattern);
            }
            return;
        }
        Input input = pattern.inputs().get(this.slot);
        if (!this.capturingSlot) {
            this.alternatives.addAll(input.alternatives());
            this.matchingItems = candidatesFor(input.alternatives().getFirst().stack().what());
            this.capturingSlot = true;
        }
        if (this.templateIndex == input.alternatives().size()) {
            this.inputs.add(this.alternatives.size() == input.alternatives().size() ? input :
                    new Input(input.multiplier(), new ObjectImmutableList<>(this.alternatives)));
            this.alternatives.clear();
            this.templateIndex = 0;
            this.capturingSlot = false;
            this.slot++;
            return;
        }
        Alternative template = input.alternatives().get(this.templateIndex);
        if (this.matchingItems.hasNext()) {
            AEItemKey candidate = this.matchingItems.next();
            if (this.liveInputs[this.slot].isValid(candidate, this.level)) {
                this.alternatives.add(new Alternative(new GenericStack(candidate, template.stack().amount()),
                        this.liveInputs[this.slot].getRemainingKey(candidate)));
                if (this.alternatives.size() > this.limit) retainPublished(pattern, TrinityPlanningDiagnosticCode.VARIANT_LIMIT);
            }
        } else {
            this.templateIndex++;
            if (this.templateIndex < input.alternatives().size()) {
                this.matchingItems = candidatesFor(input.alternatives().get(this.templateIndex).stack().what());
            }
        }
    }

    private void index(AEItemKey key) {
        if (!this.relevantItems.contains(key.getItem())) return;
        this.candidates.computeIfAbsent(key.getItem(), ignored -> new Object2ObjectAVLTreeMap<>())
                .put(this.canonicalKey.apply(key), key);
    }

    private Iterator<AEItemKey> candidatesFor(AEKey key) {
        if (!(key instanceof AEItemKey item)) return ObjectList.<AEItemKey>of().iterator();
        var indexedItems = this.candidates.get(item.getItem());
        return indexedItems == null ? ObjectList.<AEItemKey>of().iterator() : indexedItems.values().iterator();
    }

    private IPatternDetails.IInput[] resolveInputs(TrinityCraftingGraphPattern pattern) {
        for (IPatternDetails live : this.patternsFor.apply(pattern.outputs().getFirst().what())) {
            IPatternDetails original = live instanceof RoutedCraftingPatternDetails routed ? routed.delegate() : live;
            if (!(original instanceof AECraftingPattern crafting) || !crafting.canSubstitute ||
                    !TrinityPatternPublicationSignature.capture(live).equals(pattern.publication()))
                continue;
            var recipe = this.recipeId.apply(live).flatMap(this.level.getRecipeManager()::byKey);
            // Standard recipes have item-based remainders. Each complete assignment is also checked below.
            if (recipe.isEmpty() || recipe.get().value().getClass() != ShapedRecipe.class &&
                    recipe.get().value().getClass() != ShapelessRecipe.class)
                continue;
            this.craftingPattern = crafting;
            this.recipe = (CraftingRecipe) recipe.get().value();
            return live.getInputs();
        }
        return new IPatternDetails.IInput[0];
    }

    private void captureBinding(TrinityCraftingGraphPattern pattern) {
        if (this.craftingPattern == null || this.recipe == null) {
            throw new IllegalStateException("Recipe candidate capture has no live crafting recipe");
        }
        AECraftingPattern crafting = this.craftingPattern;
        CraftingRecipe recipe = this.recipe;
        ObjectList<TrinityBoundPatternInput> assignment = new ObjectArrayList<>(this.inputs.size());
        KeyCounter[] counters = new KeyCounter[this.inputs.size()];
        for (int index = 0; index < counters.length; index++) {
            Input input = this.inputs.get(index);
            Alternative alternative = input.alternatives().get(this.selected[index]);
            assignment.add(new TrinityBoundPatternInput(index, this.selected[index], alternative.stack(),
                    input.multiplier(), alternative.remainingKey()));
            counters[index] = new KeyCounter();
            counters[index].add(alternative.stack().what(), Math.multiplyExact(alternative.stack().amount(), input.multiplier()));
        }
        ObjectList<ItemStack> grid = new ObjectArrayList<>(9);
        for (int index = 0; index < 9; index++) grid.add(ItemStack.EMPTY);
        crafting.fillCraftingGrid(counters, (index, stack) -> {
            // A valid fluid alternative stands for the encoded container in the native recipe grid.
            if (GenericStack.isWrapped(stack)) {
                var encoded = crafting.getSparseInputs().get(index);
                if (encoded == null || !(encoded.what() instanceof AEItemKey item)) {
                    throw new IllegalStateException("Crafting fluid alternative has no encoded item container");
                }
                grid.set(index, item.toStack());
            } else grid.set(index, stack);
        });
        boolean consumed = true;
        for (KeyCounter counter : counters) {
            counter.removeZeros();
            consumed &= counter.isEmpty();
        }
        CraftingInput nativeInput = CraftingInput.ofPositioned(3, 3, grid).input();
        if (consumed && recipe.matches(nativeInput, this.level) &&
                pattern.outputs().getFirst().equals(GenericStack.fromItemStack(recipe.assemble(nativeInput, this.level.registryAccess())))) {
            this.bindings.add(new ObjectImmutableList<>(assignment));
        }
        int index = this.selected.length - 1;
        while (index >= 0 && ++this.selected[index] == this.inputs.get(index).alternatives().size()) {
            this.selected[index--] = 0;
        }
        if (index < 0) {
            if (this.bindings.isEmpty()) retainPublished(pattern, TrinityPlanningDiagnosticCode.UNSUPPORTED_PATTERN);
            else finish(new TrinityCraftingGraphPattern(pattern.identity(), pattern.publication(), this.bindings));
        }
    }

    private void finish(TrinityCraftingGraphPattern pattern) {
        this.graphChanged |= pattern != this.graph.patterns().get(this.patternIndex);
        this.completed.add(pattern);
        this.patternIndex++;
        this.inputs.clear();
        this.bindings.clear();
        this.alternatives.clear();
        this.templateIndex = 0;
        this.selected = new int[0];
        this.craftingPattern = null;
        this.recipe = null;
        this.slot = 0;
        this.capturingPattern = false;
        this.capturingSlot = false;
        this.matchingItems = ObjectList.<AEItemKey>of().iterator();
    }

    private void retainPublished(TrinityCraftingGraphPattern pattern, TrinityPlanningDiagnosticCode code) {
        this.graphChanged = true;
        // An unrelated, expensive recipe must not reject every request on the grid. No partial candidates escape.
        this.fallbacks.put(pattern.identity(), new TrinityPlanningDiagnostic(code,
                Component.translatable(code.translationKey),
                FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.RECIPE_INPUT_CAPTURE, TrinityDiagnosticField.LIMIT, this.limit, TrinityDiagnosticField.LEGACY_PATTERN, true)));
        finish(pattern);
    }

    private TrinityAlgorithmResult<TrinityCraftingGraphSnapshot> fail(TrinityPlanningDiagnosticCode code) {
        this.result = TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(code,
                Component.translatable(code.translationKey),
                FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.RECIPE_INPUT_CAPTURE, TrinityDiagnosticField.LIMIT, this.limit)));
        return this.result;
    }
}
