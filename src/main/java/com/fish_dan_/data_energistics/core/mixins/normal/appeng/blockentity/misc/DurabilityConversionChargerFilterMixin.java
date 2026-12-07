package com.fish_dan_.data_energistics.core.mixins.normal.appeng.blockentity.misc;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversionPower;

import appeng.api.implementations.items.IAEItemPowerStorage;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "appeng.blockentity.misc.ChargerBlockEntity$ChargerInvFilter", remap = false)
public abstract class DurabilityConversionChargerFilterMixin {

    @WrapOperation(method = { "allowInsert", "allowExtract" }, at = @At(value = "INVOKE", target = "Lappeng/util/Platform;isChargeable(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean dataEnergistics$acceptConvertedTool(ItemStack stack, Operation<Boolean> original) {
        return DurabilityConversion.isActive(stack) || original.call(stack);
    }

    @Definition(id = "PowerStorage", type = IAEItemPowerStorage.class)
    @Expression("(PowerStorage) ?")
    @WrapOperation(method = "allowExtract", at = @At("MIXINEXTRAS:EXPRESSION"))
    private IAEItemPowerStorage dataEnergistics$checkConvertedCharge(Object item, Operation<IAEItemPowerStorage> original, @Local ItemStack stack) {
        return DurabilityConversion.isActive(stack) ? DurabilityConversionPower.INSTANCE : original.call(item);
    }
}
