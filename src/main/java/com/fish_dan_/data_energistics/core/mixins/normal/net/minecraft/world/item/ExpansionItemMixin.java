package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemExtension;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class ExpansionItemMixin implements IItemExtension {

    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$allowStorageEnchanting(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (ExpansionEnchantment.supports(stack)) cir.setReturnValue(true);
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        int original = IItemExtension.super.getEnchantmentValue(stack);
        return original == 0 && ExpansionEnchantment.supports(stack) ? 10 : original;
    }

    @ModifyExpressionValue(method = { "getBarWidth", "getBarColor" },
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/item/Item;getMaxDamage(Lnet/minecraft/world/item/ItemStack;)I"))
    private int dataEnergistics$useExpandedBarMaximum(int maximum, ItemStack stack) {
        return DurabilityConversion.expandedDurability(stack, maximum);
    }
}
