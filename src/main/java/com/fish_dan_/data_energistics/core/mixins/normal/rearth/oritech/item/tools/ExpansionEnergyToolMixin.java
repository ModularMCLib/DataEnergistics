package com.fish_dan_.data_energistics.core.mixins.normal.rearth.oritech.item.tools;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.item.tools.ElectricMaceItem;
import rearth.oritech.item.tools.PortableLaserItem;
import rearth.oritech.item.tools.armor.BackstorageExoArmorItem;
import rearth.oritech.item.tools.armor.JetpackElytraItem;
import rearth.oritech.item.tools.armor.JetpackExoArmorItem;
import rearth.oritech.item.tools.armor.JetpackExoElytraItem;
import rearth.oritech.item.tools.armor.JetpackItem;
import rearth.oritech.item.tools.harvesting.ChainsawItem;
import rearth.oritech.item.tools.harvesting.DrillItem;
import rearth.oritech.item.tools.util.OritechEnergyItem;

@Restriction(require = @Condition("oritech"))
@Mixin(value = { ChainsawItem.class, DrillItem.class, ElectricMaceItem.class, PortableLaserItem.class, BackstorageExoArmorItem.class,
        JetpackItem.class, JetpackElytraItem.class, JetpackExoArmorItem.class, JetpackExoElytraItem.class }, remap = false)
public abstract class ExpansionEnergyToolMixin implements ExpansionToolCapacity {

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private long dataEnergistics$expandCapacity(long capacity, ItemStack stack) {
        return ExpansionEnchantment.feCapacity(capacity, ExpansionEnchantment.level(stack));
    }

    @ModifyReturnValue(method = { "getEnergyMaxInput", "getEnergyMaxOutput" }, at = @At("RETURN"))
    private long dataEnergistics$expandRate(long rate, ItemStack stack) {
        // The mace derives its input rate directly from the expanded capacity.
        return stack.getItem() instanceof ElectricMaceItem ? rate : ExpansionEnchantment.feTransferRate(rate, ExpansionEnchantment.level(stack));
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        var energy = EnergyApi.ITEM.getEnergyComponent();
        long capacity = ((OritechEnergyItem) stack.getItem()).getEnergyCapacity(stack);
        if (stack.getOrDefault(energy, 0L) > capacity) stack.set(energy, capacity);
    }
}
