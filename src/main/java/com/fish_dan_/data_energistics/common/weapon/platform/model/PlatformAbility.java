package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Locale;

public enum PlatformAbility {

    SHIELD(0),
    NIGHT_VISION(32),
    FLIGHT(256),
    MOVEMENT_PROTECTION(512),
    NOCLIP(1024),
    PROSPECTING(256),
    DOMAIN(64800),
    SATIETY(32),
    ARMOR(32),
    SUFFOCATION_PROTECTION(32),
    KEEP_INVENTORY(0),
    THERMAL_IMAGING(32),
    SONAR(32),
    LOW_LIGHT_VISION(32);

    public static final ObjectList<PlatformAbility> ALL = ObjectList.of(values());
    static final int ALL_MASK = (1 << ALL.size()) - 1;
    public static final Codec<Integer> FLAGS_CODEC = Codec.intRange(0, ALL_MASK);

    public final ResourceLocation research;
    public final String translationKey;
    public final String descriptionKey;
    public final int energy;
    public final int flag = 1 << ordinal();

    PlatformAbility(int energy) {
        this.energy = energy;
        var id = Data_Energistics.id(name().toLowerCase(Locale.ROOT));
        research = id.withPrefix("biochip/specialized/weapon_platform/");
        translationKey = id.withPrefix("weapon_platform.ability.").toLanguageKey("gui");
        descriptionKey = Util.makeDescriptionId("research", research.withSuffix(".description"));
    }

    public boolean available(ObjectList<ResourceLocation> upgrades) {
        return upgrades.contains(research);
    }
}
