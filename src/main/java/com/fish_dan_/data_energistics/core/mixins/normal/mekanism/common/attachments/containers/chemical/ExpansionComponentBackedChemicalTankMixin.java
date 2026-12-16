package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.attachments.containers.chemical;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
import mekanism.common.attachments.containers.chemical.ComponentBackedChemicalTank;
import mekanism.common.attachments.containers.chemical.ComponentBackedChemicalTankTank;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.BiPredicate;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ComponentBackedChemicalTankTank.class, remap = false)
public abstract class ExpansionComponentBackedChemicalTankMixin extends ComponentBackedChemicalTank {

    protected ExpansionComponentBackedChemicalTankMixin(
                                                        ItemStack stack, int index, BiPredicate<ChemicalStack, AutomationType> canExtract,
                                                        BiPredicate<ChemicalStack, AutomationType> canInsert, Predicate<ChemicalStack> validator,
                                                        LongSupplier rate, LongSupplier capacity, @Nullable ChemicalAttributeValidator attributes) {
        super(stack, index, canExtract, canInsert, validator, rate, capacity, attributes);
    }

    @Override
    public long getCapacity() {
        return ExpansionEnchantment.tankCapacity(super.getCapacity(), ExpansionEnchantment.level(attachedTo));
    }
}
