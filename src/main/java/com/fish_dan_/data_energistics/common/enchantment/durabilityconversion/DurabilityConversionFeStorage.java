package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import appeng.api.config.PowerUnit;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;

public record DurabilityConversionFeStorage(ItemStack stack) implements IEnergyStorage {

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        if (maxReceive <= 0) return 0;
        int rate = DurabilityConversion.conversionRate(stack);
        if (rate == 0) return 0;
        double capacity = DurabilityConversion.chargeCapacity(stack, rate);
        double charge = DurabilityConversion.charge(stack, rate, capacity);
        double remainingAe = capacity - charge;
        int accepted = Math.min(maxReceive, (int) Math.ceil(PowerUnit.AE.convertTo(PowerUnit.FE, remainingAe)));
        if (accepted <= 0) return 0;
        if (!simulate) DurabilityConversion.setCharge(stack, Math.min(capacity, charge + PowerUnit.FE.convertTo(PowerUnit.AE, accepted)));
        return accepted;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return (int) PowerUnit.AE.convertTo(PowerUnit.FE, DurabilityConversionPower.INSTANCE.getAECurrentPower(stack));
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) PowerUnit.AE.convertTo(PowerUnit.FE, DurabilityConversionPower.INSTANCE.getAEMaxPower(stack));
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return DurabilityConversion.isActive(stack);
    }
}
