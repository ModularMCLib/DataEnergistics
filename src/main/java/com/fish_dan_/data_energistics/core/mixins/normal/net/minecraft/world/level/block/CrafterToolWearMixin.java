package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.level.block;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(CrafterBlock.class)
public abstract class CrafterToolWearMixin {

    @ModifyReturnValue(method = "getPotentialResults", at = @At("RETURN"))
    private static Optional<RecipeHolder<CraftingRecipe>> dataEnergistics$requireToolCharge(
                                                                                            Optional<RecipeHolder<CraftingRecipe>> match, Level level, CraftingInput input) {
        return match.filter(holder -> CraftingToolWear.canCraft(input, holder.value()::getRemainingItems));
    }

    @WrapOperation(method = "dispenseFrom",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;getRemainingItems(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> dataEnergistics$convertToolWear(CraftingRecipe recipe, RecipeInput input,
                                                                   Operation<NonNullList<ItemStack>> original) {
        return CraftingToolWear.remainders((CraftingInput) input, copy -> original.call(recipe, copy));
    }
}
