package com.fish_dan_.data_energistics.integration.magic.thaumaturge.transfer;

import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter;

import appeng.api.stacks.GenericStack;

import net.minecraft.world.item.crafting.Ingredient;

import com.leclowndu93150.thaumaturge.content.infusion.InfusionJobRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe;
import com.leclowndu93150.thaumaturge.content.spell.item.SpellPartIngredient;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Reads the native crafting ingredients for packaged transfer, excluding the displayed magic costs. */
@NullMarked
public final class ThaumaturgePatternTransfer implements PatternRecipeTransferAdapter {

    @Override
    public @Nullable ObjectList<ObjectList<GenericStack>> itemInputs(Object view) {
        var ingredients = ingredients(view);
        if (ingredients == null) return null;
        var inputs = new ObjectArrayList<ObjectList<GenericStack>>(ingredients.size());
        for (var ingredient : ingredients) inputs.add(examples(ingredient));
        return inputs;
    }

    private static @Nullable List<Ingredient> ingredients(Object recipe) {
        return switch (recipe) {
            case ArcaneCraftingRecipe workbench -> workbench.getIngredients();
            case CrucibleRecipe crucible -> ObjectList.of(crucible.catalyst());
            case InfusionJobRecipe infusion -> {
                var components = infusion.components();
                var ingredients = new ObjectArrayList<Ingredient>(1 + components.size());
                ingredients.add(infusion.catalyst());
                ingredients.addAll(components);
                yield ingredients;
            }
            default -> null;
        };
    }

    private static ObjectList<GenericStack> examples(Ingredient ingredient) {
        var examples = ingredient.getCustomIngredient() instanceof SpellPartIngredient spell ?
                spell.displayStacks() : ObjectArrayList.wrap(ingredient.getItems());
        var alternatives = new ObjectArrayList<GenericStack>(examples.size());
        for (var example : examples) {
            var stack = GenericStack.fromItemStack(example);
            if (stack != null) alternatives.add(stack);
        }
        return alternatives;
    }
}
