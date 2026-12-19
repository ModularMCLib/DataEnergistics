package com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration;

import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.function.BiFunction;
import java.util.function.IntSupplier;

/** Binds item types to independent configuration components; unbound items receive the default component. */
public final class WeaponConfigurationBindings {

    private static final Reference2ObjectOpenHashMap<Item, BiFunction<Player, IntSupplier, WeaponConfigurationPanel>> BINDINGS = new Reference2ObjectOpenHashMap<>();

    static {
        BINDINGS.defaultReturnValue((player, slot) -> new WeaponConfigurationPanel());
        register(DEItems.DIGITAL_FLOATING_GUN.get(), FloatingGunConfigurationPanel::new);
    }

    private WeaponConfigurationBindings() {}

    /** Bind a factory during setup. Only the client instantiates the configuration controls. */
    public static void register(Item item, BiFunction<Player, IntSupplier, WeaponConfigurationPanel> factory) {
        BINDINGS.put(item, factory);
    }

    public static WeaponConfigurationPanel create(Item item, Player player, IntSupplier slot) {
        return BINDINGS.get(item).apply(player, slot);
    }
}
