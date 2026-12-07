package com.fish_dan_.data_energistics.common.enchantment.stance;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public final class StandardStanceEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("standard_stance"));
    public static final int MINIMUM_TABLE_COST = 5;

    private StandardStanceEnchantment() {}

    public static int advanceBowDraw(ItemStack bow, RegistryAccess registries, int duration, int remaining) {
        int level = registries.holder(KEY).map(bow::getEnchantmentLevel).orElse(0);
        if (level <= 0 || remaining <= 1) return remaining;

        // Convert the integer use timer back to elapsed ticks, then spend the next tick at the faster rate.
        int rate = 100 + 15 * Math.min(level, 3);
        long elapsed = Math.max(0L, (long) duration - remaining);
        long realTicks = (elapsed * 100 + rate - 1) / rate;
        long bonus = Math.max(0, (realTicks + 1) * rate / 100 - elapsed - 1);
        return (int) Math.max(1, remaining - bonus);
    }
}
