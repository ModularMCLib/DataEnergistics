package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.item.block.machine;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.item.block.machine.ItemBlockFluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ItemBlockFluidTank.class, remap = false)
public abstract class ExpansionFluidTankItemMixin {

    @ModifyExpressionValue(method = "addStats",
                           at = @At(value = "INVOKE", target = "Lmekanism/common/tier/FluidTankTier;getStorage()I"))
    private int dataEnergistics$displayCapacity(int capacity, ItemStack stack) {
        return ExpansionEnchantment.fluidCapacity(capacity, ExpansionEnchantment.level(stack));
    }
}
