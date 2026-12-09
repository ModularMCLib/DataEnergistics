package com.fish_dan_.data_energistics.core.mixins.normal.appeng.block.misc;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import appeng.block.misc.ChargerBlock;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChargerBlock.class, remap = false)
public abstract class DurabilityConversionChargerBlockMixin {

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lappeng/util/Platform;isChargeable(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean dataEnergistics$insertConvertedTool(ItemStack stack, Operation<Boolean> original) {
        return DurabilityConversion.isActive(stack) || original.call(stack);
    }
}
