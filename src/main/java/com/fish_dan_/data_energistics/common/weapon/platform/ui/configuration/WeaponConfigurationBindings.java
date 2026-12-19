package com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration;

import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.function.Function;
import java.util.function.IntSupplier;

/** Binds item types to independent configuration components; unbound items receive the default component. */
public final class WeaponConfigurationBindings {

    private static final Reference2ObjectOpenHashMap<Item, Function<IntSupplier, WeaponConfigurationPanel>> BINDINGS = new Reference2ObjectOpenHashMap<>();

    static {
        BINDINGS.defaultReturnValue(slot -> new WeaponConfigurationPanel());
        register(DEItems.DIGITAL_FLOATING_GUN.get(), FloatingGunConfigurationPanel::new);
    }

    private WeaponConfigurationBindings() {}

    /** Bind a client panel during setup. Read its selected slot on interaction since the menu reuses the panel. */
    public static void register(Item item, Function<IntSupplier, WeaponConfigurationPanel> factory) {
        BINDINGS.put(item, factory);
    }

    public static WeaponConfigurationPanel create(Item item, IntSupplier slot) {
        return BINDINGS.get(item).apply(slot);
    }
}
