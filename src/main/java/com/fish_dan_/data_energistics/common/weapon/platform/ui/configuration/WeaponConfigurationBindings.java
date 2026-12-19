package com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration;

import com.fish_dan_.data_energistics.common.data.DEItems;

import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

import java.util.function.Function;
import java.util.function.IntConsumer;

/** Binds item types to independent configuration components; unbound items receive the default component. */
public final class WeaponConfigurationBindings {

    private static final Reference2ObjectOpenHashMap<Item, Function<IntConsumer, WeaponConfigurationPanel>> BINDINGS = new Reference2ObjectOpenHashMap<>();

    static {
        BINDINGS.defaultReturnValue(ignored -> new WeaponConfigurationPanel());
        register(DEItems.DIGITAL_FLOATING_GUN.get(), FloatingGunConfigurationPanel::new);
    }

    private WeaponConfigurationBindings() {}

    /** Bind a factory during setup. Each menu side builds its own component tree. */
    public static void register(Item item, Function<IntConsumer, WeaponConfigurationPanel> factory) {
        BINDINGS.put(item, factory);
    }

    public static WeaponConfigurationPanel create(Item item, IntConsumer ammunitionSelection) {
        return BINDINGS.get(item).apply(ammunitionSelection);
    }
}
