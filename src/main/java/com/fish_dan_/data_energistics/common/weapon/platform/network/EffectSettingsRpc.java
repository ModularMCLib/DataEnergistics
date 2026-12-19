package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.SuppressedEffects;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;

import java.util.function.UnaryOperator;

/** Effect edits use the current server registry and the chip installed in the open menu. */
public final class EffectSettingsRpc {

    public static final String TOGGLE = "data_energistics:weapon_platform_effect_suppression";
    public static final String CATEGORY = "data_energistics:weapon_platform_effect_category";

    private EffectSettingsRpc() {}

    @RPCPacket(TOGGLE)
    public static void toggle(RPCSender sender, ResourceLocation effect) {
        if (BuiltInRegistries.MOB_EFFECT.containsKey(effect)) edit(sender, settings -> settings.toggle(effect));
    }

    @RPCPacket(CATEGORY)
    public static void category(RPCSender sender, MobEffectCategory category, boolean suppressed) {
        edit(sender, settings -> settings.withCategory(category, suppressed));
    }

    private static void edit(RPCSender sender, UnaryOperator<SuppressedEffects> update) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        if (runtime == null || !runtime.inventory.upgrades().research.contains(PlatformChipUpgrades.EFFECT_SUPPRESSION)) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, SuppressedEffects.DEFAULT);
        runtime.platform.set(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, update.apply(current));
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }
}
