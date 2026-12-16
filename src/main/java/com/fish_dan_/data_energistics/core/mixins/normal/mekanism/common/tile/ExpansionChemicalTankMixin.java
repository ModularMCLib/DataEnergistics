package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.tile;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.upgrade.ChemicalTankUpgradeData;
import mekanism.common.upgrade.IUpgradeData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = TileEntityChemicalTank.class, remap = false)
public abstract class ExpansionChemicalTankMixin implements ExpansionCapacity {

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        var tank = ((TileEntityChemicalTank) (Object) this).getChemicalTank();
        ((ExpansionCapacity) tank).dataEnergistics$updateExpansionCapacity(level);
    }

    @Inject(method = "getUpgradeData(Lnet/minecraft/core/HolderLookup$Provider;)Lmekanism/common/upgrade/ChemicalTankUpgradeData;", at = @At("RETURN"))
    private void dataEnergistics$exportLevel(HolderLookup.Provider provider, CallbackInfoReturnable<ChemicalTankUpgradeData> cir) {
        cir.getReturnValue().components.putInt(ExpansionEnchantment.LEVEL_TAG, ((ExpansionLevel) this).dataEnergistics$getExpansionLevel());
    }

    @Inject(method = "parseUpgradeData", at = @At("HEAD"))
    private void dataEnergistics$importLevel(HolderLookup.Provider provider, IUpgradeData upgrade, CallbackInfo ci) {
        if (upgrade instanceof ChemicalTankUpgradeData data) {
            ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(data.components.getInt(ExpansionEnchantment.LEVEL_TAG));
        }
    }
}
