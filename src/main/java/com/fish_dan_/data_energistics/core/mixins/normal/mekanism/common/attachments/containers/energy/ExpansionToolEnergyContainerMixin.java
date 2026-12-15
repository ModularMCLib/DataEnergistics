package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.attachments.containers.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;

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

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private long dataEnergistics$expandCapacity(long capacity) {
        return attachedTo.getItem() instanceof ExpansionToolCapacity ?
                ExpansionEnchantment.feCapacity(capacity, ExpansionEnchantment.level(attachedTo)) : capacity;
    }

    @ModifyReturnValue(method = { "getInsertRate", "getExtractRate" }, at = @At("RETURN"))
    private long dataEnergistics$expandRate(long rate) {
        return attachedTo.getItem() instanceof ExpansionToolCapacity ?
                ExpansionEnchantment.feTransferRate(rate, ExpansionEnchantment.level(attachedTo)) : rate;
    }
}
