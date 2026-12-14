package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemExtension;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class ExpansionItemMixin implements IItemExtension {

    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$allowStorageEnchanting(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(ExpansionEnchantment.SUPPORTED_ITEMS)) cir.setReturnValue(true);
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return stack.is(ExpansionEnchantment.SUPPORTED_ITEMS) ? 10 : IItemExtension.super.getEnchantmentValue(stack);
    }
}
