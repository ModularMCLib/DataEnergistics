package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item.enchantment;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Enchantment.class)
public abstract class ExpansionSupportMixin {

    @ModifyReturnValue(method = { "isSupportedItem", "canEnchant" }, at = @At("RETURN"))
    private boolean dataEnergistics$acceptBasicStorageCells(boolean supported, ItemStack stack) {
        var enchantment = (Enchantment) (Object) this;
        return supported || enchantment.definition().supportedItems().unwrapKey().filter(ExpansionEnchantment.SUPPORTED_ITEMS::equals).isPresent()
                && ExpansionEnchantment.isBasicStorageCell(stack);
    }
}
