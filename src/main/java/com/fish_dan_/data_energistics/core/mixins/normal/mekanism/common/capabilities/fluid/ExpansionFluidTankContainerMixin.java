package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.capabilities.fluid;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.neoforged.neoforge.fluids.FluidStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.fluid.FluidTankFluidTank;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = FluidTankFluidTank.class, remap = false)
public abstract class ExpansionFluidTankContainerMixin extends BasicFluidTank implements ExpansionCapacity {

    @Unique
    private int dataEnergistics$expansionLevel;

    protected ExpansionFluidTankContainerMixin(
                                               int capacity, BiPredicate<FluidStack, AutomationType> canExtract,
                                               BiPredicate<FluidStack, AutomationType> canInsert, Predicate<FluidStack> validator,
                                               @Nullable IContentsListener listener) {
        super(capacity, canExtract, canInsert, validator, listener);
    }

    @Override
    public int getCapacity() {
        return ExpansionEnchantment.fluidCapacity(super.getCapacity(), dataEnergistics$expansionLevel);
    }

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        dataEnergistics$expansionLevel = level;
    }
}
