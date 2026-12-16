package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.tile.factory;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.upgrade.MachineUpgradeData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = TileEntityFactory.class, remap = false)
public abstract class ExpansionFactoryMixin {

    @Inject(method = "parseUpgradeData", at = @At("HEAD"))
    private void dataEnergistics$restoreLevel(HolderLookup.Provider provider, IUpgradeData upgrade, CallbackInfo ci) {
        if (upgrade instanceof MachineUpgradeData data && data.energyContainer instanceof ExpansionLevel previous) {
            ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(previous.dataEnergistics$getExpansionLevel());
        }
    }
}
