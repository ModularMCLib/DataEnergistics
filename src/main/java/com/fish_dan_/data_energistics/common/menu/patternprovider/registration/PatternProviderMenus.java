package com.fish_dan_.data_energistics.common.menu.patternprovider.registration;

import com.fish_dan_.data_energistics.api.registry.provider.menu.PatternProviderMenuRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.menu.PatternProviderRedstoneMenu;

import appeng.menu.AEBaseMenu;

import net.minecraft.world.inventory.AbstractContainerMenu;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Native menu factories frozen by common setup and resolved only when a menu is opened. */
@NullMarked
public final class PatternProviderMenus {

    private static final Reference2ObjectMap<Class<?>, PatternProviderMenuRegistration<?>> REGISTRATIONS = new Reference2ObjectOpenHashMap<>();

    private PatternProviderMenus() {}

    public static void register(PatternProviderMenuRegistration<?> declaration) {
        REGISTRATIONS.put(declaration.menuType(), declaration);
    }

    /** Applies a registered factory after native construction; unregistered menus retain their explicit attachment. */
    public static void initialize(AEBaseMenu menu) {
        for (Class<?> type = menu.getClass(); type != AbstractContainerMenu.class; type = type.getSuperclass()) {
            var registration = REGISTRATIONS.get(type);
            if (registration != null) {
                ((PatternProviderMenuAccess) menu).dataEnergistics$attachProviderRedstoneMenu(create(registration, menu));
                return;
            }
        }
    }

    private static <M extends AEBaseMenu> @Nullable PatternProviderRedstoneMenu create(
                                                                                       PatternProviderMenuRegistration<M> registration, AEBaseMenu menu) {
        return registration.factory().apply(registration.menuType().cast(menu));
    }
}
