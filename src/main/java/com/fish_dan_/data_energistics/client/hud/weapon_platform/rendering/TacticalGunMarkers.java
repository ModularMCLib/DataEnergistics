package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import org.jspecify.annotations.Nullable;

/** Index each snapshot once. A target's caption depends only on the subset of occupied weapon slots. */
final class TacticalGunMarkers {

    private static final String[] MARKERS = { "#1", "#2", "#3", "#4", "#5", "#6", "#7", "#8" };
    private final Int2IntOpenHashMap assignments = new Int2IntOpenHashMap(WeaponPlatformInventory.CHIP_SLOT);
    private final @Nullable Component[] captions = new @Nullable Component[1 << WeaponPlatformInventory.CHIP_SLOT];
    private PlatformSnapshot displayed = PlatformSnapshot.EMPTY;

    static String marker(int slot) {
        return MARKERS[slot];
    }

    void update(PlatformSnapshot snapshot) {
        if (displayed == snapshot) return;
        displayed = snapshot;
        assignments.clear();
        for (var gun : snapshot.guns()) {
            if (gun.target() >= 0 && gun.settings().enabled()) assignments.mergeInt(gun.target(), 1 << gun.slot(), (slots, slot) -> slots | slot);
        }
    }

    @Nullable
    Component caption(int entity) {
        int mask = assignments.get(entity);
        if (mask == 0) return null;
        if (captions[mask] == null) {
            var slots = Component.literal(marker(Integer.numberOfTrailingZeros(mask)));
            for (int rest = mask & (mask - 1); rest != 0; rest &= rest - 1) {
                slots.append(" · ").append(marker(Integer.numberOfTrailingZeros(rest)));
            }
            captions[mask] = Component.translatable("hud.data_energistics.weapon_platform.target_weapons", slots);
        }
        return captions[mask];
    }
}
