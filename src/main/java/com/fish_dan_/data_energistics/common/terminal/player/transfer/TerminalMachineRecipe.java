package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.stacks.AEItemKey;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.NullMarked;

/** Native item inputs that can be checked on both sides of a machine transfer. */
@NullMarked
public final class TerminalMachineRecipe {

    private TerminalMachineRecipe() {}

    public static boolean isMachine(Recipe<?> recipe) {
        var type = recipe.getType();
        return type != RecipeType.CRAFTING && type != RecipeType.SMITHING && type != RecipeType.STONECUTTING;
    }

    public static boolean accepts(Ingredient ingredient, AEItemKey key, long amount) {
        if (amount <= 0 || amount > key.getMaxStackSize()) return false;
        ItemStack item = key.toStack((int) amount);
        if (!ingredient.test(item)) return false;
        for (ItemStack option : ingredient.getItems()) {
            if (option.getCount() == amount && ItemStack.isSameItem(option, item)) return true;
        }
        return false;
    }

    public static boolean usesMachine(Recipe<?> recipe, BlockState state) {
        if (recipe.getToastSymbol().getItem() instanceof BlockItem symbol &&
                symbol.getBlock() != Blocks.CRAFTING_TABLE && state.is(symbol.getBlock()))
            return true;
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        return type != null && state.is(TagKey.create(Registries.BLOCK,
                Data_Energistics.id("terminal_recipe_inputs/" + type.getNamespace() + "/" + type.getPath())));
    }

    public static boolean acceptsSingleItem(Recipe<?> recipe, AEItemKey key, long amount, Level level) {
        var ingredients = recipe.getIngredients();
        if (amount > key.getMaxStackSize() || ingredients.size() > 1 ||
                ingredients.size() == 1 && !accepts(ingredients.getFirst(), key, amount))
            return false;
        try {
            return matchesSingleItem(recipe, key.toStack((int) amount), level) &&
                    (amount == 1 || !ingredients.isEmpty() || !matchesSingleItem(recipe, key.toStack((int) amount - 1), level));
        } catch (ClassCastException incompatibleInputType) {
            // Recipes with a different native RecipeInput cannot be verified through SingleRecipeInput.
            return false;
        }
    }

    @SuppressWarnings("unchecked") // The native matches bridge rejects recipes requiring another input type.
    private static boolean matchesSingleItem(Recipe<?> recipe, ItemStack item, Level level) {
        return ((Recipe<RecipeInput>) recipe).matches(new SingleRecipeInput(item), level);
    }
}
