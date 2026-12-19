package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

import java.util.Locale;

public enum HudModule implements StringRepresentable {

    COMPASS(7),
    WEAPONS(49),
    NETWORK(7),
    TARGETS(975),
    GUIDES(7),
    ORES(3);

    public static final ObjectList<HudModule> ALL = ObjectList.of(values());
    public static final Codec<HudModule> CODEC = StringRepresentable.fromValues(HudModule::values);
    @Getter
    private final String serializedName = name().toLowerCase(Locale.ROOT);
    public final String translationKey = Data_Energistics.id("weapon_platform.module").toLanguageKey("hud", serializedName);
    public final int fields;

    HudModule(int fields) {
        this.fields = fields;
    }
}
