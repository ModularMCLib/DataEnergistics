package com.fish_dan_.data_energistics.config.client.hud.tactical;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

import java.util.Locale;

/** Client-only layout identities; these never change the shared HUD module ordinals. */
public enum TacticalHudWidget implements StringRepresentable {

    LEFT_WEAPONS,
    RIGHT_WEAPONS,
    REAL_TIME,
    GAME_TIME,
    SESSION_TIME,
    CONNECTION,
    ENERGY,
    FLOW,
    COORDINATES;

    public static final ObjectList<TacticalHudWidget> ALL = ObjectList.of(values());
    public static final Codec<TacticalHudWidget> CODEC = StringRepresentable.fromValues(TacticalHudWidget::values);
    @Getter
    private final String serializedName = name().toLowerCase(Locale.ROOT);
    private final String translationKey = Data_Energistics.id("weapon_platform.widget").toLanguageKey("hud", serializedName);

    public String translationKey() {
        return translationKey;
    }

    public boolean weapons() {
        return this == LEFT_WEAPONS || this == RIGHT_WEAPONS;
    }

    public boolean fixedToHeader() {
        return switch (this) {
            case REAL_TIME, GAME_TIME, SESSION_TIME, COORDINATES -> true;
            default -> false;
        };
    }
}
