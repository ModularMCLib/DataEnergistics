package com.fish_dan_.data_energistics.core.mixins.normal.rearth.oritech.item.other;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionItemCapacity;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.init.OritechConfig;
import rearth.oritech.item.other.SmallEnergyStorageBlockItem;

@Restriction(require = @Condition("oritech"))
@Mixin(value = SmallEnergyStorageBlockItem.class, remap = false)
public abstract class ExpansionSmallStorageItemMixin implements ExpansionItemCapacity {

    @ModifyArgs(method = "getEnergyStorage",
                at = @At(value = "INVOKE",
                         target = "Lrearth/oritech/api/energy/containers/SimpleEnergyItemStorage;<init>(JJJLnet/minecraft/world/item/ItemStack;)V"))
    private void dataEnergistics$expandItemCapacity(Args args) {
        ItemStack stack = args.get(3);
        int level = ExpansionEnchantment.level(stack);
        args.set(0, ExpansionEnchantment.feTransferRate(args.get(0), level));
        args.set(1, ExpansionEnchantment.feTransferRate(args.get(1), level));
        args.set(2, ExpansionEnchantment.feCapacity(args.get(2), level));
    }

    @ModifyReturnValue(method = "getBarWidth", at = @At("RETURN"))
    private int dataEnergistics$displayFillLevel(int width, ItemStack stack) {
        int level = ExpansionEnchantment.level(stack);
        if (level == 0) return width;

        long capacity = ExpansionEnchantment.feCapacity(OritechConfig.smallEnergyStorage.energyCapacity.get(), level);
        long energy = stack.getOrDefault(EnergyApi.ITEM.getEnergyComponent(), 0L);
        return Math.clamp((int) Math.round(13.0D * energy / capacity), 0, 13);
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        var component = EnergyApi.ITEM.getEnergyComponent();
        long capacity = ExpansionEnchantment.feCapacity(OritechConfig.smallEnergyStorage.energyCapacity.get(), ExpansionEnchantment.level(stack));
        if (stack.getOrDefault(component, 0L) > capacity) stack.set(component, capacity);
    }
}
