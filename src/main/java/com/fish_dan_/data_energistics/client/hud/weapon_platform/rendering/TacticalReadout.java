package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import lombok.RequiredArgsConstructor;

/** Render-thread cache keyed by the displayed tenths, so small motion reuses the same text. */
@RequiredArgsConstructor
enum TacticalReadout {

    DISTANCE(" m", false),
    DISTANCE_KM(" km", false),
    ALTITUDE(" m", true),
    ALTITUDE_KM(" km", true),
    SPEED(" m/s", false);

    private static final int CACHE_SIZE = 256;
    private final String unit;
    private final boolean signed;
    private final Long2ObjectLinkedOpenHashMap<Component> values = new Long2ObjectLinkedOpenHashMap<>();

    static Component distance(double meters, boolean signed) {
        if (Math.abs(meters) >= 1000) return (signed ? ALTITUDE_KM : DISTANCE_KM).format(Math.round(meters / 1000 * 10));
        return (signed ? ALTITUDE : DISTANCE).format(Math.round(meters * 10));
    }

    static Component speed(Vec3 velocity) {
        return SPEED.format(Math.round(velocity.length() * 200));
    }

    private Component format(long tenths) {
        Component cached = values.getAndMoveToFirst(tenths);
        if (cached != null) return cached;
        var text = Component.literal(Double.toString(tenths / 10d)).append(unit);
        if (signed && tenths >= 0) text = Component.literal("+").append(text);
        if (values.size() == CACHE_SIZE) values.removeLast();
        values.putAndMoveToFirst(tenths, text);
        return text;
    }
}
