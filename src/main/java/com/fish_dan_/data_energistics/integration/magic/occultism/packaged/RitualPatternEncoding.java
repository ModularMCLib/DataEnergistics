package com.fish_dan_.data_energistics.integration.magic.occultism.packaged;

import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import com.klikli_dev.occultism.crafting.recipe.RitualRecipe;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

/** Converts viewer ingredients and display stacks to the material inputs and outputs of a ritual. */
final class RitualPatternEncoding {

    private RitualPatternEncoding() {}

    static @Nullable ItemStack complete(ServerLevel level, RitualRecipe recipe, ItemStack encodedPattern) {
        var processing = encodedPattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (processing == null) return null;

        var ingredients = new ObjectArrayList<Ingredient>();
        ingredients.add(recipe.getActivationItem());
        ingredients.addAll(recipe.getIngredients());
        var supplied = PackagedPatternEncoding.suppliedInputs(processing);
        var inputs = new ObjectArrayList<@Nullable GenericStack>(processing.sparseInputs());
        var useItem = recipe.getItemToUse();
        if (recipe.requiresItemUse()) {
            if (useItem == null) return null;
            ingredients.add(useItem);
        }
        var assigned = PackagedIngredientAssignment.match(ingredients, supplied);
        boolean changed = false;
        if (assigned == null && useItem != null && recipe.requiresItemUse()) {
            ingredients.removeLast();
            assigned = PackagedIngredientAssignment.match(ingredients, supplied);
            var candidates = useItem.getItems();
            if (assigned == null || candidates.length == 0) return null;
            inputs.add(new GenericStack(AEItemKey.of(candidates[0]), 1));
            changed = true;
        }

        var nominalResult = recipe.getResultItem(level.registryAccess());
        var nominalKey = AEItemKey.of(nominalResult);
        var dummy = AEItemKey.of(recipe.getRitualDummy());
        var outputs = new ObjectArrayList<@Nullable GenericStack>(processing.sparseOutputs());
        var actual = assigned == null ? ItemStack.EMPTY : RitualItemResult.preview(level, recipe, assigned.getFirst(),
                assigned.subList(1, recipe.getIngredients().size() + 1));
        for (int i = 0; i < outputs.size(); i++) {
            var output = outputs.get(i);
            if (output == null) continue;
            // JEI also labels the ritual's guide icon as an output.
            if (output.what().equals(dummy) && !output.what().equals(nominalKey)) {
                outputs.set(i, null);
                changed = true;
            } else if (!actual.isEmpty() && output.what().equals(nominalKey) &&
                    output.amount() == nominalResult.getCount() && !ItemStack.matches(nominalResult, actual)) {
                        outputs.set(i, GenericStack.fromItemStack(actual));
                        changed = true;
                    }
        }
        if (outputs.stream().allMatch(output -> output == null)) return null;
        if (!changed) return encodedPattern;
        var result = encodedPattern.copy();
        result.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(inputs, outputs));
        return result;
    }
}
