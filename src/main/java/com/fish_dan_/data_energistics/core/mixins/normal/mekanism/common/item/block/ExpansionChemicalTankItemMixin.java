package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.item.block;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.item.block.ItemBlockChemicalTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ItemBlockChemicalTank.class, remap = false)
public abstract class ExpansionChemicalTankItemMixin {

    @ModifyExpressionValue(method = "appendHoverText",
                           at = @At(value = "INVOKE", target = "Lmekanism/common/tier/ChemicalTankTier;getStorage()J"))
    private long dataEnergistics$displayCapacity(long capacity, ItemStack stack) {
        return ExpansionEnchantment.tankCapacity(capacity, ExpansionEnchantment.level(stack));
    }
}
