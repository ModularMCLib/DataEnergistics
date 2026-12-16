package com.fish_dan_.data_energistics.core.mixins.normal.rearth.oritech.neoforge;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.api.energy.containers.SimpleEnergyItemStorage;
import rearth.oritech.item.tools.armor.BaseJetpackItem;
import rearth.oritech.neoforge.NeoforgeEnergyApiImpl.ContainerStorageWrapper;
import rearth.oritech.util.TooltipHelper;

import java.util.List;

@Restriction(require = @Condition("oritech"))
@Mixin(value = ContainerStorageWrapper.class, remap = false)
public abstract class ExpansionItemEnergyCapabilityMixin implements ExpansionToolCapacity {

    @Shadow
    @Final
    public EnergyApi.EnergyStorage container;

    @Override
    public boolean dataEnergistics$supportsExpansion(ItemStack stack) {
        return container instanceof SimpleEnergyItemStorage && container.getCapacity() > 0;
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        long capacity = container.getCapacity();
        if (container.getAmount() > capacity) {
            container.setAmount(capacity);
            container.update();
        }
    }

    @Override
    public void dataEnergistics$updateTooltip(List<Component> lines) {
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            if (line.getContents() instanceof TranslatableContents contents && contents.getKey().equals("tooltip.oritech.energy_indicator")) {
                var current = Component.translatable(contents.getKey(), TooltipHelper.getEnergyText(container.getAmount()),
                        TooltipHelper.getEnergyText(container.getCapacity()));
                lines.set(i, current.setStyle(line.getStyle()));
            }
        }
    }

    @Override
    public int dataEnergistics$barWidth(ItemStack stack, int original) {
        if (stack.getItem() instanceof BaseJetpackItem jetpack) {
            var fuel = jetpack.getStoredFluid(stack);
            if (fuel.getAmount() > jetpack.getFuelUsage() && jetpack.isValidFuel(fuel.getFluid())) return original;
        }
        return (int) Math.round(13 * Math.clamp((double) container.getAmount() / container.getCapacity(), 0, 1));
    }
}
