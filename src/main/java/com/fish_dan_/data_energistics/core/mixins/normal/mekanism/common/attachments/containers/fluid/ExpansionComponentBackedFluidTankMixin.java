package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.attachments.containers.fluid;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.common.attachments.containers.fluid.ComponentBackedFluidTank;
import mekanism.common.attachments.containers.fluid.ComponentBackedFluidTankFluidTank;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.BiPredicate;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ComponentBackedFluidTankFluidTank.class, remap = false)
public abstract class ExpansionComponentBackedFluidTankMixin extends ComponentBackedFluidTank {

    protected ExpansionComponentBackedFluidTankMixin(
                                                     ItemStack stack, int index, BiPredicate<FluidStack, AutomationType> canExtract,
                                                     BiPredicate<FluidStack, AutomationType> canInsert, Predicate<FluidStack> validator,
                                                     IntSupplier rate, IntSupplier capacity) {
        super(stack, index, canExtract, canInsert, validator, rate, capacity);
    }

    @Override
    public int getCapacity() {
        return ExpansionEnchantment.fluidCapacity(super.getCapacity(), ExpansionEnchantment.level(attachedTo));
    }
}
