package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

import java.util.Locale;

public enum HudModule implements StringRepresentable {

    COMPASS(HudField.DIRECTIONS, HudField.BEARING, HudField.TICKS),
    WEAPONS(HudField.NAME, HudField.HEAT, HudField.AMMUNITION),
    NETWORK(HudField.CONNECTION, HudField.ENERGY, HudField.FLOW),
    TARGETS(HudField.NAME, HudField.DISTANCE, HudField.SPEED, HudField.ALTITUDE, HudField.MOTION, HudField.HEALTH, HudField.BINARY, HudField.TARGET),
    GUIDES(HudField.LASER, HudField.TRAJECTORY, HudField.IMPACT),
    ORES(HudField.NAME, HudField.DISTANCE);

    public static final ObjectList<HudModule> ALL = ObjectList.of(values());
    public static final Codec<HudModule> CODEC = StringRepresentable.fromValues(HudModule::values);
    @Getter
    private final String serializedName = name().toLowerCase(Locale.ROOT);
    public final String translationKey = Data_Energistics.id("weapon_platform.module").toLanguageKey("hud", serializedName);
    public final ObjectList<HudField> options;
    public final int fields;

    HudModule(HudField... options) {
        this.options = ObjectList.of(options);
        int mask = 0;
        for (var option : options) mask |= option.flag;
        fields = mask;
    }

    public boolean available(PlatformUnlocks unlocks) {
        return unlocks.has(Feature.TACTICAL_HUD) && (this != TARGETS || unlocks.has(Feature.RADAR));
    }
}
