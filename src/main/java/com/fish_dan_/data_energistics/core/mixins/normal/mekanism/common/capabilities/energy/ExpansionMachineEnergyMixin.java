package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.capabilities.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = MachineEnergyContainer.class, remap = false)
public abstract class ExpansionMachineEnergyMixin implements ExpansionLevel {

    @Unique
    private int dataEnergistics$expansionLevel;

    // Mekanism recalculates the native maximum whenever energy upgrades change.
    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private long dataEnergistics$expandCapacity(long capacity) {
        return ExpansionEnchantment.feCapacity(capacity, dataEnergistics$expansionLevel);
    }

    @Override
    public int dataEnergistics$getExpansionLevel() {
        return dataEnergistics$expansionLevel;
    }

    @Override
    public void dataEnergistics$setExpansionLevel(int level) {
        dataEnergistics$expansionLevel = level;
        var container = (MachineEnergyContainer<?>) (Object) this;
        container.setEnergy(container.getEnergy());
    }
}
