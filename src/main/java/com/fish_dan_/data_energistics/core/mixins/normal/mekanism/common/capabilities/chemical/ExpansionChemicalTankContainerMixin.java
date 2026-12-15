package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.capabilities.chemical;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
import mekanism.common.capabilities.chemical.ChemicalTankChemicalTank;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ChemicalTankChemicalTank.class, remap = false)
public abstract class ExpansionChemicalTankContainerMixin extends BasicChemicalTank implements ExpansionCapacity {

    @Unique
    private int dataEnergistics$expansionLevel;

    protected ExpansionChemicalTankContainerMixin(
                                                  long capacity, BiPredicate<ChemicalStack, AutomationType> canExtract,
                                                  BiPredicate<ChemicalStack, AutomationType> canInsert, Predicate<ChemicalStack> validator,
                                                  @Nullable ChemicalAttributeValidator attributes, @Nullable IContentsListener listener) {
        super(capacity, canExtract, canInsert, validator, attributes, listener, null);
    }

    @Override
    public long getCapacity() {
        return ExpansionEnchantment.tankCapacity(super.getCapacity(), dataEnergistics$expansionLevel);
    }

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        dataEnergistics$expansionLevel = level;
    }
}
