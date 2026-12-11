package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import appeng.api.stacks.AEItemKey;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;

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
}
