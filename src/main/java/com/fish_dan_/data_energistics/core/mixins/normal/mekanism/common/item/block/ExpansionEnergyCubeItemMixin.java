package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.item.block;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionItemCapacity;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.item.block.ItemBlockEnergyCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = ItemBlockEnergyCube.class, remap = false)
public abstract class ExpansionEnergyCubeItemMixin implements ExpansionItemCapacity {

    @ModifyExpressionValue(method = "appendHoverText",
                           at = @At(value = "INVOKE",
                                    target = "Lmekanism/common/tier/EnergyCubeTier;getMaxEnergy()J"))
    private long dataEnergistics$displayExpandedCapacity(long capacity, ItemStack stack) {
        return ExpansionEnchantment.feCapacity(capacity, ExpansionEnchantment.level(stack));
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        for (var storage : ContainerType.ENERGY.getAttachmentContainersIfPresent(stack)) {
            long capacity = storage.getMaxEnergy();
            if (storage.getEnergy() > capacity) storage.setEnergy(capacity);
        }
    }
}
