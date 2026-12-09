package com.fish_dan_.data_energistics.core.mixins.normal.net.neoforged.neoforge.capabilities;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversionFeStorage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ItemCapability;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemCapability.class, remap = false)
public abstract class DurabilityConversionItemCapabilityMixin {

    // Eligibility is a property of each enchanted stack, including tools from other mods.
    @Inject(method = "getCapability", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$convertedEnergy(ItemStack stack, @Nullable Object context, CallbackInfoReturnable<Object> cir) {
        if ((Object) this == Capabilities.EnergyStorage.ITEM && DurabilityConversion.isActive(stack)) {
            cir.setReturnValue(new DurabilityConversionFeStorage(stack));
        }
    }
}
