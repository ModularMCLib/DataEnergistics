package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.attachments.containers.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.AutomationType;
import mekanism.common.attachments.containers.energy.ComponentBackedEnergyContainer;
import mekanism.common.attachments.containers.energy.ComponentBackedEnergyCubeContainer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.LongSupplier;
import java.util.function.Predicate;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ComponentBackedEnergyCubeContainer.class, remap = false)
public abstract class ExpansionEnergyCubeItemContainerMixin extends ComponentBackedEnergyContainer {

    protected ExpansionEnergyCubeItemContainerMixin(ItemStack stack, int index, Predicate<AutomationType> canExtract,
                                                    Predicate<AutomationType> canInsert, LongSupplier rate, LongSupplier capacity) {
        super(stack, index, canExtract, canInsert, rate, capacity);
    }

    @Override
    public long getMaxEnergy() {
        return ExpansionEnchantment.feCapacity(super.getMaxEnergy(), ExpansionEnchantment.level(attachedTo));
    }

    @Override
    protected long getInsertRate(@Nullable AutomationType automationType) {
        return ExpansionEnchantment.feTransferRate(super.getInsertRate(automationType), ExpansionEnchantment.level(attachedTo));
    }

    @Override
    protected long getExtractRate(@Nullable AutomationType automationType) {
        return ExpansionEnchantment.feTransferRate(super.getExtractRate(automationType), ExpansionEnchantment.level(attachedTo));
    }
}
