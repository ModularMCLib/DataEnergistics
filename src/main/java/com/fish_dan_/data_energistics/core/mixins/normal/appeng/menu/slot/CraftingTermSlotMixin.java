package com.fish_dan_.data_energistics.core.mixins.normal.appeng.menu.slot;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;
import com.fish_dan_.data_energistics.common.item.powered.PoweredCraftingEnergyHelper;

import appeng.menu.slot.CraftingTermSlot;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CraftingTermSlot.class)
@NullMarked
public abstract class CraftingTermSlotMixin {

    @ModifyReturnValue(method = "findRecipe", at = @At("RETURN"))
    private @Nullable RecipeHolder<CraftingRecipe> dataEnergistics$requireToolCharge(
                                                                                     @Nullable RecipeHolder<CraftingRecipe> recipe, CraftingInput input) {
        return recipe == null || CraftingToolWear.canCraft(input, recipe.value()::getRemainingItems) ? recipe : null;
    }

    @WrapOperation(method = "getRemainingItems",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;getRemainingItems(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> dataEnergistics$convertToolWear(CraftingRecipe recipe, RecipeInput input,
                                                                   Operation<NonNullList<ItemStack>> original) {
        return CraftingToolWear.remainders((CraftingInput) input, copy -> original.call(recipe, copy));
    }

    @WrapOperation(method = "extractItemsByRecipe",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/Recipe;matches(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Z"))
    private static boolean dataEnergistics$requireSubstituteCharge(Recipe<CraftingInput> recipe, RecipeInput input, Level level,
                                                                   Operation<Boolean> original) {
        return original.call(recipe, input, level) && CraftingToolWear.canCraft((CraftingInput) input, recipe::getRemainingItems);
    }

    @Inject(
            method = "getRemainingItems",
            at = @At("RETURN"))
    private void dataEnergistics$consumePoweredRemainderEnergy(
                                                               CraftingInput ic,
                                                               Level level,
                                                               CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        NonNullList<ItemStack> remainders = cir.getReturnValue();
        PoweredCraftingEnergyHelper.consumeEnergyFromCraftingRemainders(ic, remainders);
    }
}
