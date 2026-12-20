package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import lombok.RequiredArgsConstructor;

import java.util.Locale;

/** Bit assignments are local to each module. A field shared by several modules keeps its bit. */
@RequiredArgsConstructor
public enum HudField {

    NAME(1),
    DISTANCE(2),
    SPEED(128),
    ALTITUDE(256),
    MOTION(512),
    HEALTH(4),
    BINARY(8),
    HEAT(16),
    AMMUNITION(32),
    TARGET(64),
    LASER(1),
    TRAJECTORY(2),
    IMPACT(4),
    DIRECTIONS(1),
    BEARING(2),
    TICKS(4),
    CONNECTION(1),
    ENERGY(2),
    FLOW(4);

    public final int flag;
    public final String translationKey = Data_Energistics.id("weapon_platform.field").toLanguageKey("hud", name().toLowerCase(Locale.ROOT));
}
