package com.fish_dan_.data_energistics.common.enchantment.trident;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public final class SkewerEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("skewer"));
    public static final int MINIMUM_TABLE_COST = 15;
    static final int MAX_LEVEL = 3;

    private SkewerEnchantment() {}

    public static int extraPasses(ServerLevel level, ItemStack weapon) {
        var registries = level.registryAccess();
        if (registries.holder(Enchantments.PIERCING).map(weapon::getEnchantmentLevel).orElse(0) > 0) return 0;
        return registries.holder(KEY).filter(weapon::supportsEnchantment).map(enchantment -> Math.min(MAX_LEVEL, weapon.getEnchantmentLevel(enchantment))).orElse(0);
    }

    public static boolean isIncompatible(Holder<Enchantment> first, Holder<Enchantment> second) {
        return first.is(KEY) && second.is(Enchantments.PIERCING) || second.is(KEY) && first.is(Enchantments.PIERCING);
    }
}
