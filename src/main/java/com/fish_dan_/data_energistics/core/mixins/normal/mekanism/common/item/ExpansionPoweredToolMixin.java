package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.item;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;

import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.gear.ItemElectricBow;
import mekanism.common.item.gear.ItemFreeRunners;
import mekanism.common.item.gear.ItemMekaSuitArmor;
import org.spongepowered.asm.mixin.Mixin;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = { ItemEnergized.class, ItemElectricBow.class, ItemFreeRunners.class, ItemMekaSuitArmor.class }, remap = false)
public abstract class ExpansionPoweredToolMixin implements ExpansionToolCapacity {

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        for (var storage : ContainerType.ENERGY.getAttachmentContainersIfPresent(stack)) {
            long capacity = storage.getMaxEnergy();
            if (storage.getEnergy() > capacity) storage.setEnergy(capacity);
        }
    }
}
