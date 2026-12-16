package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.attachments.containers.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.PortableEnergyExpansion;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.attachments.containers.ComponentBackedContainer;
import mekanism.common.attachments.containers.energy.AttachedEnergy;
import mekanism.common.attachments.containers.energy.ComponentBackedEnergyContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ComponentBackedEnergyContainer.class, remap = false)
public abstract class ExpansionToolEnergyContainerMixin extends ComponentBackedContainer<Long, AttachedEnergy> {

    protected ExpansionToolEnergyContainerMixin(ItemStack stack, int index) {
        super(stack, index);
    }

    @ModifyReturnValue(method = { "getMaxEnergy", "getInsertRate", "getExtractRate" }, at = @At("RETURN"))
    private long dataEnergistics$expandLimit(long amount) {
        return ExpansionEnchantment.feCapacity(amount, PortableEnergyExpansion.level(attachedTo));
    }
}
