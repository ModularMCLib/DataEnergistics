package com.fish_dan_.data_energistics.client.screen.patternprovider;

import com.fish_dan_.data_energistics.api.registry.provider.client.PatternProviderScreenRegistration;

import appeng.menu.AEBaseMenu;

import net.minecraft.world.inventory.AbstractContainerMenu;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Menu-class bindings for native provider screen extensions. */
@NullMarked
public final class PatternProviderScreens {

    private static final Reference2ObjectMap<Class<?>, PatternProviderScreenRegistration> SCREENS = new Reference2ObjectOpenHashMap<>();

    private PatternProviderScreens() {}

    public static void register(PatternProviderScreenRegistration registration) {
        SCREENS.put(registration.menuType(), registration);
    }

    public static @Nullable PatternProviderScreenRegistration find(Class<? extends AEBaseMenu> menuType) {
        for (Class<?> type = menuType; type != AbstractContainerMenu.class; type = type.getSuperclass()) {
            var registration = SCREENS.get(type);
            if (registration != null) {
                return registration;
            }
        }
        return null;
    }
}
