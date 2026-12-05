package com.fish_dan_.data_energistics.common.data;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.loot.ChestEnchantmentLoot;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.mojang.serialization.MapCodec;

public final class DELootModifiers {

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS = DeferredRegister.create(
            NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Data_Energistics.MOD_ID);

    static {
        LOOT_MODIFIERS.register("archers_instinct_chest", () -> ChestEnchantmentLoot.ARCHERS_INSTINCT_CODEC);
        LOOT_MODIFIERS.register("chest_enchantment", () -> ChestEnchantmentLoot.CODEC);
    }

    private DELootModifiers() {}

    public static void register(IEventBus modEventBus) {
        LOOT_MODIFIERS.register(modEventBus);
    }
}
