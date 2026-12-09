package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.util.Platform;

import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

public enum DurabilityConversionPower implements IAEItemPowerStorage {

    INSTANCE;

    public static @Nullable IAEItemPowerStorage findChargeable(ItemStack stack) {
        if (DurabilityConversion.isActive(stack)) return INSTANCE;
        var item = stack.getItem();
        return Platform.isChargeable(stack) ? (IAEItemPowerStorage) item : null;
    }

    @Override
    public double injectAEPower(ItemStack stack, double amount, Actionable mode) {
        int rate = DurabilityConversion.conversionRate(stack);
        if (rate == 0 || !Double.isFinite(amount) || amount <= 0) return amount;
        double capacity = (double) stack.getMaxDamage() * rate;
        double current = DurabilityConversion.charge(stack, rate, capacity);
        double next = Math.min(current + amount, capacity);
        if (next > current && mode == Actionable.MODULATE) DurabilityConversion.setCharge(stack, next);
        return Math.max(0, amount - (next - current));
    }

    @Override
    public double extractAEPower(ItemStack stack, double amount, Actionable mode) {
        return 0;
    }

    @Override
    public double getAEMaxPower(ItemStack stack) {
        return (double) stack.getMaxDamage() * DurabilityConversion.conversionRate(stack);
    }

    @Override
    public double getAECurrentPower(ItemStack stack) {
        int rate = DurabilityConversion.conversionRate(stack);
        return rate == 0 ? 0 : DurabilityConversion.charge(stack, rate);
    }

    @Override
    public AccessRestriction getPowerFlow(ItemStack stack) {
        return AccessRestriction.WRITE;
    }

    @Override
    public double getChargeRate(ItemStack stack) {
        return getAEMaxPower(stack);
    }
}
