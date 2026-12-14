package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item.crafting;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.CommonHooks;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(RecipeManager.class)
public abstract class CraftingRecipeManagerMixin {

    @ModifyReturnValue(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;",
                       at = @At("RETURN"))
    private <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> dataEnergistics$requireToolCharge(
                                                                                                                     Optional<RecipeHolder<T>> match, RecipeType<T> type, I input) {
        // ResultSlot has already handed out the preview by the time it looks up the remainders.
        // It must still settle the physical ingredients if a crafting callback changed their state.
        if (!(input instanceof CraftingInput crafting) || CommonHooks.getCraftingPlayer() != null) return match;
        return match.filter(holder -> !(holder.value() instanceof CraftingRecipe recipe) ||
                CraftingToolWear.canCraft(crafting, recipe::getRemainingItems));
    }

    @WrapOperation(method = "getRemainingItemsFor",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/Recipe;getRemainingItems(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/core/NonNullList;"))
    private <I extends RecipeInput> NonNullList<ItemStack> dataEnergistics$convertToolWear(Recipe<I> recipe, I input,
                                                                                           Operation<NonNullList<ItemStack>> original) {
        if (input instanceof CraftingInput crafting && recipe instanceof CraftingRecipe) {
            return CraftingToolWear.remainders(crafting, copy -> original.call(recipe, copy));
        }
        return original.call(recipe, input);
    }
}
