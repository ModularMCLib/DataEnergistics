package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item.enchantment;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Enchantment.class)
public abstract class DurabilityConversionEnchantmentMixin {

    @Inject(method = "isSupportedItem", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$checkDamageableTool(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        Enchantment enchantment = (Enchantment) (Object) this;
        if (enchantment.definition().supportedItems().unwrapKey().filter(DurabilityConversion.SUPPORTED_ITEMS::equals).isPresent()) {
            cir.setReturnValue(DurabilityConversion.canConvert(stack));
        }
    }
}
