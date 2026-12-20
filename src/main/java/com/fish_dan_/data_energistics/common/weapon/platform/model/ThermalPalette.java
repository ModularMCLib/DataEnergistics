package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

import java.util.Locale;

/** Stable saved names for the platform's selectable thermal display. */
public enum ThermalPalette implements StringRepresentable {

    WHITE_HOT,
    FALSE_COLOR,
    OVERLAY;

    public static final ObjectList<ThermalPalette> ALL = ObjectList.of(values());
    public static final Codec<ThermalPalette> CODEC = StringRepresentable.fromValues(ThermalPalette::values);
    @Getter
    private final String serializedName = name().toLowerCase(Locale.ROOT);
    public final String translationKey = Data_Energistics.id("weapon_platform.thermal_palette").toLanguageKey("gui", serializedName);
}
