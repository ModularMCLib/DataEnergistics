package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc.Action;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Only categories with a platform-wide switch create a toggle next to their detail button. */
enum PlatformSettingCategory {

    HUD(Action.HUD),
    ATTACK(Action.ATTACK),
    DEFENSE(Action.PROTECTION, PlatformAbility.ARMOR, PlatformAbility.SUFFOCATION_PROTECTION, PlatformAbility.KEEP_INVENTORY),
    MOBILITY(null, PlatformAbility.MOVEMENT_PROTECTION, PlatformAbility.NOCLIP),
    SUPPORT(null, PlatformAbility.LOW_LIGHT_VISION, PlatformAbility.THERMAL_IMAGING, PlatformAbility.SONAR,
            PlatformAbility.NIGHT_VISION, PlatformAbility.SATIETY),
    PROSPECTING(null),
    EFFECTS(null);

    static final ObjectList<PlatformSettingCategory> ALL = ObjectList.of(values());
    final @Nullable Action action;
    final ObjectList<PlatformAbility> toggles;
    private final int toggleMask;
    final String translationKey = Data_Energistics.id("weapon_platform.category").toLanguageKey("gui",
            name().toLowerCase(Locale.ROOT));

    PlatformSettingCategory(@Nullable Action action, PlatformAbility... toggles) {
        this.action = action;
        this.toggles = ObjectList.of(toggles);
        int mask = 0;
        for (var toggle : toggles) mask |= toggle.flag;
        toggleMask = mask;
    }

    boolean available(PlatformUnlocks unlocks) {
        return switch (this) {
            case HUD -> unlocks.has(Feature.TACTICAL_HUD);
            case ATTACK, DEFENSE -> true;
            case MOBILITY -> (unlocks.abilities() & (PlatformAbility.FLIGHT.flag | toggleMask)) != 0;
            case SUPPORT -> (unlocks.abilities() & toggleMask) != 0;
            case PROSPECTING -> unlocks.has(PlatformAbility.PROSPECTING);
            case EFFECTS -> unlocks.has(Feature.EFFECT_SUPPRESSION);
        };
    }
}
