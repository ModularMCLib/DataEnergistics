package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.stacks.AEItemKey;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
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
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;

/** Native item inputs that can be checked on both sides of a machine transfer. */
@NullMarked
public final class TerminalMachineRecipe {

    private TerminalMachineRecipe() {}

    public static boolean isMachine(Recipe<?> recipe) {
        var type = recipe.getType();
        return type != RecipeType.CRAFTING && type != RecipeType.SMITHING && type != RecipeType.STONECUTTING;
    }

    /**
     * A registered transfer may address a real crafting grid backed by the machine's inventory.
     * Use its declared dimensions, never the number of slots in the menu (which may include the output).
     * Ordinary machine inputs retain their one-to-one mapping. A null result rejects an incompatible layout.
     */
    public static @Nullable List<Ingredient> mappedInputs(Recipe<?> recipe, Container container, int slots) {
        var inputs = recipe.getIngredients();
        if (!(container instanceof CraftingContainer grid)) return inputs.size() == slots ? inputs : null;
        int width = grid.getWidth();
        int height = grid.getHeight();
        int size = inputs.size();
        if (width <= 0 || height <= 0 || (long) width * height != slots || size == 0 || size > slots ||
                !recipe.canCraftInDimensions(width, height))
            return null;
        if (size == slots) return inputs;

        // A linear list is safe to wrap only if the recipe permits both a single row and a single column.
        // Otherwise find the exact rectangle accepted by the native recipe, preserving internal gaps.
        int stride = width;
        if (!recipe.canCraftInDimensions(size, 1) || !recipe.canCraftInDimensions(1, size)) {
            stride = 0;
            for (int w = Math.min(width, size); w > 0 && size <= w * height; w--) {
                if (size % w != 0 || !recipe.canCraftInDimensions(w, size / w)) continue;
                if (stride != 0) return null;
                stride = w;
            }
            if (stride == 0) return null;
        }
        var expanded = NonNullList.withSize(slots, Ingredient.EMPTY);
        for (int i = 0; i < size; i++) expanded.set(i / stride * width + i % stride, inputs.get(i));
        return expanded;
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

    /** Explicit block tags take precedence over the toast block and viewer-supplied workstation variants. */
    public static boolean usesMachine(Recipe<?> recipe, BlockState state, BooleanSupplier viewerMatch) {
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        if (type == null) return false;
        var machines = TagKey.create(Registries.BLOCK,
                Data_Energistics.id("terminal_recipe_inputs/" + type.getNamespace() + "/" + type.getPath()));
        if (BuiltInRegistries.BLOCK.getTag(machines).isPresent()) return state.is(machines);
        if (recipe.getToastSymbol().getItem() instanceof BlockItem symbol &&
                symbol.getBlock() != Blocks.CRAFTING_TABLE && state.is(symbol.getBlock()))
            return true;
        return viewerMatch.getAsBoolean();
    }

    static boolean acceptsSingleItem(Recipe<?> recipe, AEItemKey key, long amount, Level level, boolean viewerInputs) {
        var ingredients = recipe.getIngredients();
        if (amount > key.getMaxStackSize() || ingredients.size() > 1 ||
                ingredients.size() == 1 && !accepts(ingredients.getFirst(), key, amount))
            return false;
        try {
            return matchesSingleItem(recipe, key.toStack((int) amount), level) &&
                    (amount == 1 || !ingredients.isEmpty() || !matchesSingleItem(recipe, key.toStack((int) amount - 1), level));
        } catch (ClassCastException incompatibleInputType) {
            // A custom RecipeInput has no SingleRecipeInput bridge. Only a complete viewer request can supply it.
            return viewerInputs;
        }
    }

    @SuppressWarnings("unchecked") // The native matches bridge rejects recipes requiring another input type.
    private static boolean matchesSingleItem(Recipe<?> recipe, ItemStack item, Level level) {
        return ((Recipe<RecipeInput>) recipe).matches(new SingleRecipeInput(item), level);
    }
}
