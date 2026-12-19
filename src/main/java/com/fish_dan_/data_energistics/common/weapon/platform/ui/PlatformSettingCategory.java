package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc.Action;

import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Only categories with a platform-wide switch create a toggle next to their detail button. */
@RequiredArgsConstructor
enum PlatformSettingCategory {

    HUD(Action.HUD),
    ATTACK(Action.ATTACK),
    DEFENSE(Action.PROTECTION),
    MOBILITY(null),
    SUPPORT(null),
    PROSPECTING(null),
    EFFECTS(null);

    static final ObjectList<PlatformSettingCategory> ALL = ObjectList.of(values());
    final @Nullable Action action;
    final String translationKey = Data_Energistics.id("weapon_platform.category").toLanguageKey("gui", name().toLowerCase(Locale.ROOT));
}
