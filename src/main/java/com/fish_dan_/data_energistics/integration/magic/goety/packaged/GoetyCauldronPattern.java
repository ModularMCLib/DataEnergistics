package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import com.Polarice3.Goety.common.crafting.CauldronRecipe;
import com.Polarice3.Goety.common.crafting.CauldronSusStewRecipe;
import com.Polarice3.Goety.common.items.ModItems;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Maps the cauldron's native operations to the processing pattern's exact items and slot order. */
@NullMarked
public final class GoetyCauldronPattern {

    public static final ResourceLocation ITEMS_RECIPE = ResourceLocation.fromNamespaceAndPath("goety", "cauldron");
    public static final ResourceLocation BREWING_TYPE = ResourceLocation.fromNamespaceAndPath("goety", "brewing");
    public static final ResourceLocation ITEM_BREW = Data_Energistics.id("goety/item_brew");
    public static final int BOTTLES_PER_BREW = 3;
    private static final int MAX_FIXED_MATERIALS = 32;
    private static final int MAX_BREW_MATERIALS = 38;

    private GoetyCauldronPattern() {}

    public static @Nullable CauldronRecipe fixedRecipe(ServerLevel level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        return holder != null && holder.value() instanceof CauldronRecipe recipe ? recipe : null;
    }

    private static @Nullable FixedInputs completeFixedInputs(CauldronRecipe recipe, ObjectList<GenericStack> supplied) {
        int ingredients = recipe.getIngredients().size();
        if (!validServings(recipe) || ingredients > MAX_FIXED_MATERIALS) return null;
        var takeWith = recipe.getTakeWith();
        int containers = takeWith.isEmpty() ? 0 : recipe.getLevelLeft();
        int total = 0;
        int required = ingredients + 2 + containers;
        for (var input : supplied) {
            if (input.amount() <= 0 || input.amount() > required - total) return null;
            total += (int) input.amount();
        }
        int missing = required - total;
        if (missing > containers + 2) return null;
        if (missing == 0) {
            var pot = fixed(recipe, counters(supplied));
            return pot == null ? null : new FixedInputs(pot, ObjectList.of());
        }
        var container = Arrays.stream(takeWith.getItems())
                .min(Comparator.comparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem())))
                .orElse(ItemStack.EMPTY);
        // The roles may overlap with native recipe ingredients. Let the exact assignment choose which are missing.
        for (int activation = 0; activation <= 1; activation++) {
            for (int ladle = 0; ladle <= 1; ladle++) {
                int take = missing - activation - ladle;
                if (take < 0 || take > containers || take > 0 && container.isEmpty()) continue;
                var added = new ObjectArrayList<GenericStack>(3);
                if (activation > 0) added.add(new GenericStack(AEItemKey.of(ModItems.NIGHTSHADE_BLOSSOM.get()), 1));
                if (ladle > 0) added.add(new GenericStack(AEItemKey.of(ModItems.CAULDRON_LADLE.get()), 1));
                if (take > 0) added.add(new GenericStack(AEItemKey.of(container), take));
                var inputs = counters(supplied);
                for (var input : added) inputs[0].add(input.what(), input.amount());
                var pot = fixed(recipe, inputs);
                if (pot != null) return new FixedInputs(pot, added);
            }
        }
        return null;
    }

    static @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation id, ItemStack pattern) {
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (processing == null) return null;
        if (ITEM_BREW.equals(id)) {
            var plan = brew(processing, PackagedPatternEncoding.suppliedInputs(processing));
            if (plan == null) return null;
            var product = GoetyBrewPreview.assemble(level, plan.materials());
            if (product.isEmpty()) return null;
            var encoded = new EncodedProcessingPattern(processing.sparseInputs(),
                    ObjectList.of(new GenericStack(AEItemKey.of(product), plan.servings())));
            var item = pattern.copy();
            item.set(AEComponents.ENCODED_PROCESSING_PATTERN, encoded);
            return PackagedPatternEncoding.withReturns(item, encoded, plan.servings(), plan.remainders());
        }

        var output = firstOutput(processing);
        if (output == null || !(output.what() instanceof AEItemKey key)) return null;
        var recipe = fixedRecipe(level, id);
        if (recipe == null) return null;
        var completed = completeFixedInputs(recipe, compact(processing.sparseInputs()));
        if (completed == null) return null;
        var plan = completed.pot();

        var product = product(level, recipe, plan);
        if (product.isEmpty() || key.getItem() != product.getItem()) return null;
        var inputs = new ObjectArrayList<@Nullable GenericStack>(processing.sparseInputs());
        int next = 0;
        for (var addition : completed.added()) {
            while (next < inputs.size() && inputs.get(next) != null) next++;
            if (next >= AEProcessingPattern.MAX_INPUT_SLOTS) return null;
            if (next == inputs.size()) inputs.add(addition);
            else inputs.set(next, addition);
        }
        var outputs = new ObjectArrayList<>(processing.sparseOutputs());
        outputs.set(outputs.indexOf(output), new GenericStack(AEItemKey.of(product), (long) product.getCount() * plan.servings()));
        var encoded = new EncodedProcessingPattern(inputs, outputs);
        var item = pattern.copy();
        item.set(AEComponents.ENCODED_PROCESSING_PATTERN, encoded);
        return PackagedPatternEncoding.withReturns(item, encoded, (long) product.getCount() * plan.servings(), plan.remainders());
    }

    static @Nullable GenericStack firstOutput(EncodedProcessingPattern pattern) {
        for (var output : pattern.sparseOutputs()) if (output != null) return output;
        return null;
    }

    static @Nullable Pot fixed(CauldronRecipe recipe, KeyCounter[] supplied) {
        var ingredients = recipe.getIngredients();
        if (!validServings(recipe) || ingredients.size() > MAX_FIXED_MATERIALS) return null;

        var roles = new ObjectArrayList<Ingredient>();
        roles.add(Ingredient.of(ModItems.NIGHTSHADE_BLOSSOM.get()));
        roles.addAll(ingredients);
        roles.add(Ingredient.of(ModItems.CAULDRON_LADLE.get()));

        Ingredient takeWith = recipe.getTakeWith();
        if (!takeWith.isEmpty()) {
            for (int index = 0; index < recipe.getLevelLeft(); index++) roles.add(takeWith);
        }
        var assigned = PackagedIngredientAssignment.match(roles, supplied);
        if (assigned == null) return null;
        int ladle = ingredients.size() + 1;
        return new Pot(assigned.subList(0, ladle), assigned.get(ladle),
                assigned.subList(ladle + 1, assigned.size()), recipe.getLevelLeft());
    }

    static @Nullable Pot brew(EncodedProcessingPattern processing, KeyCounter[] supplied) {
        var inputs = compact(processing.sparseInputs());
        if (inputs.size() < 4) return null;
        var first = inputs.getFirst();
        var ladle = inputs.get(inputs.size() - 2);
        var bottles = inputs.getLast();
        if (!(first.what() instanceof AEItemKey starter) || starter.getItem() != Items.NETHER_WART || first.amount() != 1 ||
                !(ladle.what() instanceof AEItemKey ladleKey) || ladleKey.getItem() != ModItems.CAULDRON_LADLE.get() || ladle.amount() != 1 ||
                !(bottles.what() instanceof AEItemKey bottleKey) || bottleKey.getItem() != Items.GLASS_BOTTLE || bottles.amount() != BOTTLES_PER_BREW)
            return null;

        var materials = new ObjectArrayList<ItemStack>();
        for (int index = 0; index < inputs.size() - 2; index++) {
            var input = inputs.get(index);
            if (!(input.what() instanceof AEItemKey key) || input.amount() <= 0 ||
                    input.amount() > MAX_BREW_MATERIALS - materials.size())
                return null;
            for (long count = 0; count < input.amount(); count++) materials.add(key.toStack());
        }
        var expected = counters(inputs)[0];
        var actual = new KeyCounter();
        for (var counter : supplied) actual.addAll(counter);
        if (expected.size() != actual.size()) return null;
        for (var entry : expected) if (entry.getLongValue() != actual.get(entry.getKey())) return null;

        var containers = new ObjectArrayList<ItemStack>(BOTTLES_PER_BREW);
        for (int index = 0; index < BOTTLES_PER_BREW; index++) containers.add(bottleKey.toStack());
        return new Pot(materials, ladleKey.toStack(), containers, BOTTLES_PER_BREW);
    }

    static ItemStack product(ServerLevel level, CauldronRecipe recipe, Pot pot) {
        var materials = new SimpleContainer(pot.materials().subList(1, pot.materials().size()).toArray(ItemStack[]::new));
        if (!recipe.matches(materials, level)) return ItemStack.EMPTY;
        return recipe instanceof CauldronSusStewRecipe stew ? stew.assemble(materials, level.registryAccess()) : recipe.getResultItem(level.registryAccess());
    }

    private static boolean validServings(CauldronRecipe recipe) {
        return recipe.getLevelLeft() > 0 && recipe.getLevelLeft() <= BOTTLES_PER_BREW;
    }

    static boolean isBrew(AEItemKey key) {
        var item = key.getItem();
        return item == ModItems.BREW.get() || item == ModItems.SPLASH_BREW.get() ||
                item == ModItems.LINGERING_BREW.get() || item == ModItems.GAS_BREW.get();
    }

    private static ObjectList<GenericStack> compact(List<@Nullable GenericStack> slots) {
        var inputs = new ObjectArrayList<GenericStack>(slots.size());
        for (var input : slots) if (input != null) inputs.add(input);
        return inputs;
    }

    private static KeyCounter[] counters(ObjectList<GenericStack> inputs) {
        var supplied = new KeyCounter();
        for (var stack : inputs) supplied.add(stack.what(), stack.amount());
        return new KeyCounter[] { supplied };
    }

    private record FixedInputs(Pot pot, ObjectList<GenericStack> added) {}

    record Pot(ObjectList<ItemStack> materials, ItemStack ladle, ObjectList<ItemStack> containers, int servings) {

        CompoundTag save(ServerLevel level, ItemStack expected) {
            var registries = level.registryAccess();
            var tag = new CompoundTag();
            tag.put("materials", GoetyPackagedJob.save(registries, materials));
            tag.put("ladle", ladle.save(registries));
            tag.put("containers", GoetyPackagedJob.save(registries, containers));
            tag.putInt("servings", servings);
            tag.put("expected", expected.save(registries));
            return tag;
        }

        static Pot load(PackagedMachineOperation operation) {
            var tag = operation.progress();
            return new Pot(GoetyPackagedJob.load(operation, "materials"),
                    ItemStack.parse(operation.level().registryAccess(), tag.getCompound("ladle")).orElseThrow(),
                    GoetyPackagedJob.load(operation, "containers"), tag.getInt("servings"));
        }

        KeyCounter remainders() {
            var returned = new KeyCounter();
            for (var material : materials) {
                var remainder = remainder(material);
                if (!remainder.isEmpty()) returned.add(AEItemKey.of(remainder), remainder.getCount());
            }
            return returned;
        }

        static ItemStack remainder(ItemStack material) {
            return material.is(Items.POWDER_SNOW_BUCKET) ? new ItemStack(Items.BUCKET) : material.getCraftingRemainingItem();
        }
    }
}
