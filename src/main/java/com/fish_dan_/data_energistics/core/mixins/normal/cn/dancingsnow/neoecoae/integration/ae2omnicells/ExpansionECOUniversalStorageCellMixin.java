package com.fish_dan_.data_energistics.core.mixins.normal.cn.dancingsnow.neoecoae.integration.ae2omnicells;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import cn.dancingsnow.neoecoae.integration.ae2omnicells.ECOUniversalStorageCell;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = { @Condition("neoecoae"), @Condition("ae2omnicells") })
@Pseudo
@Mixin(value = ECOUniversalStorageCell.class, remap = false)
public abstract class ExpansionECOUniversalStorageCellMixin {

    @Shadow
    @Final
    private ItemStack stack;

    @ModifyReturnValue(method = "getTotalBytes", at = @At("RETURN"))
    private long dataEnergistics$expandMatrixBytes(long bytes) {
        return ExpansionEnchantment.aeStorageBytes(bytes, ExpansionEnchantment.level(stack));
    }
}
