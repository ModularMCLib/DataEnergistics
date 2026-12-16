package com.fish_dan_.data_energistics.core.mixins.normal.cn.dancingsnow.neoecoae.integration.ae2omnicells;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import cn.dancingsnow.neoecoae.integration.ae2omnicells.item.ECOUniversalStorageCellItem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Restriction(require = { @Condition("neoecoae"), @Condition("ae2omnicells") })
@Pseudo
@Mixin(value = ECOUniversalStorageCellItem.class, remap = false)
public abstract class ExpansionOmniTooltipMixin {

    // Even small enchanted matrices need ECO's long-capacity tooltip instead of the fixed-size parent tooltip.
    @ModifyConstant(method = "appendHoverText", constant = @Constant(longValue = 2147482624L))
    private long dataEnergistics$useMatrixTooltip(long threshold, ItemStack stack) {
        return ExpansionEnchantment.level(stack) > 0 ? 0 : threshold;
    }

    @ModifyExpressionValue(method = "appendHoverText",
                           at = @At(value = "INVOKE",
                                    target = "Lcn/dancingsnow/neoecoae/integration/ae2omnicells/item/ECOUniversalStorageCellItem;getECOStorageTotalBytes()J"))
    private long dataEnergistics$showMatrixBytes(long bytes, ItemStack stack) {
        return ExpansionEnchantment.aeStorageBytes(bytes, ExpansionEnchantment.level(stack));
    }
}
