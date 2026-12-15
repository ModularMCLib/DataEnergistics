package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.integration.energy.forgeenergy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;

import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.common.attachments.containers.energy.ComponentBackedEnergyContainer;
import mekanism.common.attachments.containers.energy.ComponentBackedEnergyHandler;
import mekanism.common.integration.energy.forgeenergy.ForgeEnergyIntegration;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ForgeEnergyIntegration.class, remap = false)
public abstract class ExpansionItemEnergyCapabilityMixin implements ExpansionToolCapacity {

    @Shadow
    @Final
    private IStrictEnergyHandler handler;

    @Override
    public boolean dataEnergistics$supportsExpansion(ItemStack stack) {
        if (!(handler instanceof ComponentBackedEnergyHandler itemHandler)) return false;
        for (var container : itemHandler.getContainers()) {
            if (container instanceof ComponentBackedEnergyContainer) return true;
        }
        return false;
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        if (!(handler instanceof ComponentBackedEnergyHandler itemHandler)) return;
        for (var container : itemHandler.getContainers()) {
            if (!(container instanceof ComponentBackedEnergyContainer)) continue;
            long capacity = container.getMaxEnergy();
            if (container.getEnergy() > capacity) container.setEnergy(capacity);
        }
    }
}
