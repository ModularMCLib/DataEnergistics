package com.fish_dan_.data_energistics.core.mixins.normal.appeng.blockentity.misc;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversionPower;

import appeng.api.implementations.items.IAEItemPowerStorage;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "appeng.blockentity.misc.ChargerBlockEntity$ChargerInvFilter", remap = false)
public abstract class DurabilityConversionChargerFilterMixin {

    @WrapOperation(method = "allowInsert", at = @At(value = "INVOKE", target = "Lappeng/util/Platform;isChargeable(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean dataEnergistics$acceptConvertedTool(ItemStack stack, Operation<Boolean> original) {
        return DurabilityConversion.isActive(stack) || original.call(stack);
    }

    @WrapOperation(method = "allowExtract", at = @At(value = "INVOKE", target = "Lappeng/util/Platform;isChargeable(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean dataEnergistics$recognizeConvertedTool(ItemStack stack, Operation<Boolean> original,
                                                           @Share("convertedTool") LocalBooleanRef convertedTool) {
        boolean active = DurabilityConversion.isActive(stack);
        convertedTool.set(active);
        return active || original.call(stack);
    }

    @Definition(id = "PowerStorage", type = IAEItemPowerStorage.class)
    @Expression("(PowerStorage) ?")
    @WrapOperation(method = "allowExtract", at = @At("MIXINEXTRAS:EXPRESSION"))
    private IAEItemPowerStorage dataEnergistics$checkConvertedCharge(Object item, Operation<IAEItemPowerStorage> original,
                                                                     @Share("convertedTool") LocalBooleanRef convertedTool) {
        return convertedTool.get() ? DurabilityConversionPower.INSTANCE : original.call(item);
    }
}
