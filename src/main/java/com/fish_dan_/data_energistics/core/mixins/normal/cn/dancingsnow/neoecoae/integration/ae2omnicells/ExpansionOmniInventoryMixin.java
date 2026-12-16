package com.fish_dan_.data_energistics.core.mixins.normal.cn.dancingsnow.neoecoae.integration.ae2omnicells;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import cn.dancingsnow.neoecoae.integration.ae2omnicells.OmniLongCapacityProvider;
import com.llamalad7.mixinextras.sugar.Local;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Restriction(require = { @Condition("neoecoae"), @Condition("ae2omnicells") })
@Pseudo
@Mixin(targets = "com.wintercogs.ae2omnicells.common.me.AEUniversalCellInventory", remap = false)
public abstract class ExpansionOmniInventoryMixin {

    @Shadow
    @Final
    @Mutable
    private long totalBytesEff;

    // ECO installs its long capacity at constructor return. Apply the enchantment afterwards, once per inventory.
    @Inject(method = "<init>", at = @At("RETURN"), order = 1100)
    private void dataEnergistics$expandOmniBytes(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack) {
        if (stack.getItem() instanceof OmniLongCapacityProvider omni) {
            totalBytesEff = ExpansionEnchantment.aeStorageBytes(omni.getOmniTotalBytes(), ExpansionEnchantment.level(stack));
        }
    }
}
