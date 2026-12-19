package com.fish_dan_.data_energistics.common.weapon.platform.model;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import lombok.Getter;

import java.util.Locale;

/** The outcome of a single gun's tick, carried by the tactical snapshot. */
public enum GunState implements StringRepresentable {

    DISABLED,
    OVERHEATED,
    NETWORK,
    SEARCHING,
    PATROLLING,
    APPROACHING,
    COOLDOWN,
    RESOURCES,
    FIRING,
    ERROR,
    SCOUTING;

    public static final Codec<GunState> CODEC = StringRepresentable.fromValues(GunState::values);

    @Getter
    private final String serializedName = name().toLowerCase(Locale.ROOT);
}
