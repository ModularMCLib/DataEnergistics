package com.fish_dan_.data_energistics.core.mixins.normal.net.neoforged.neoforge.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionToolCapacity;
import com.fish_dan_.data_energistics.common.enchantment.PortableEnergyExpansion;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ComponentEnergyStorage.class, remap = false)
public abstract class ExpansionComponentEnergyStorageMixin implements ExpansionToolCapacity {

    @Shadow
    @Final
    protected MutableDataComponentHolder parent;

    @Shadow
    @Final
    protected DataComponentType<Integer> energyComponent;

    @Shadow
    public abstract int getMaxEnergyStored();

    @ModifyExpressionValue(method = { "getMaxEnergyStored", "getEnergyStored", "setEnergy", "receiveEnergy", "extractEnergy" },
                           at = {
                                   @At(value = "FIELD", target = "Lnet/neoforged/neoforge/energy/ComponentEnergyStorage;capacity:I"),
                                   @At(value = "FIELD", target = "Lnet/neoforged/neoforge/energy/ComponentEnergyStorage;maxReceive:I"),
                                   @At(value = "FIELD", target = "Lnet/neoforged/neoforge/energy/ComponentEnergyStorage;maxExtract:I")
                           },
                           require = 6)
    private int dataEnergistics$expandLimit(int amount) {
        if (!(parent instanceof ItemStack stack) || !dataEnergistics$supportsExpansion(stack)) return amount;
        return ExpansionEnchantment.feLimit(amount, PortableEnergyExpansion.level(stack));
    }

    @Override
    public boolean dataEnergistics$supportsExpansion(ItemStack stack) {
        return parent == stack && stack.getMaxStackSize() == 1;
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        int capacity = getMaxEnergyStored();
        if (parent == stack && stack.getOrDefault(energyComponent, 0) > capacity) stack.set(energyComponent, capacity);
    }
}
