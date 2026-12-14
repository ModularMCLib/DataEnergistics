package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.capabilities.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import mekanism.common.capabilities.energy.EnergyCubeEnergyContainer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = EnergyCubeEnergyContainer.class, remap = false)
public abstract class EnergyCubeEnergyContainerMixin extends BasicEnergyContainer implements ExpansionLevel {

    @Unique
    private int dataEnergistics$expansionLevel;

    protected EnergyCubeEnergyContainerMixin(long capacity, Predicate<AutomationType> canExtract,
                                             Predicate<AutomationType> canInsert, @Nullable IContentsListener listener) {
        super(capacity, canExtract, canInsert, listener);
    }

    @Override
    public long getMaxEnergy() {
        return ExpansionEnchantment.feCapacity(super.getMaxEnergy(), dataEnergistics$expansionLevel);
    }

    @ModifyReturnValue(method = "getInsertRate", at = @At("RETURN"))
    private long dataEnergistics$expandInsertRate(long rate) {
        return ExpansionEnchantment.feTransferRate(rate, dataEnergistics$expansionLevel);
    }

    @ModifyReturnValue(method = "getExtractRate", at = @At("RETURN"))
    private long dataEnergistics$expandExtractRate(long rate) {
        return ExpansionEnchantment.feTransferRate(rate, dataEnergistics$expansionLevel);
    }

    @Override
    public int dataEnergistics$getExpansionLevel() {
        return dataEnergistics$expansionLevel;
    }

    @Override
    public void dataEnergistics$setExpansionLevel(int level) {
        dataEnergistics$expansionLevel = level;
        long capacity = getMaxEnergy();
        if (getEnergy() > capacity) setEnergy(capacity);
    }
}
