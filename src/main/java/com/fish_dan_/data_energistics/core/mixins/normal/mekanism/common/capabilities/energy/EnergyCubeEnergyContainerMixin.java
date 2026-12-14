package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.capabilities.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import mekanism.common.capabilities.energy.EnergyCubeEnergyContainer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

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

    @Override
    protected long getInsertRate(@Nullable AutomationType automationType) {
        return ExpansionEnchantment.feTransferRate(super.getInsertRate(automationType), dataEnergistics$expansionLevel);
    }

    @Override
    protected long getExtractRate(@Nullable AutomationType automationType) {
        return ExpansionEnchantment.feTransferRate(super.getExtractRate(automationType), dataEnergistics$expansionLevel);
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
