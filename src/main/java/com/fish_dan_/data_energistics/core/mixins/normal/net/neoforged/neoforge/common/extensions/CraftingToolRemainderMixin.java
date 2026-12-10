package com.fish_dan_.data_energistics.core.mixins.normal.net.neoforged.neoforge.common.extensions;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(IItemStackExtension.class)
public interface CraftingToolRemainderMixin {

    @WrapOperation(method = "getCraftingRemainingItem",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getCraftingRemainingItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack dataEnergistics$convertCraftingWear(Item item, ItemStack stack, Operation<ItemStack> original) {
        return CraftingToolWear.itemRemainder(stack, copy -> original.call(item, copy));
    }
}
