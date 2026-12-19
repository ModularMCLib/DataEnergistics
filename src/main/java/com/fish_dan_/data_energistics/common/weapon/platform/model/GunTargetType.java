package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/** Each automatic targeting category owns one bit in both platform and per-gun settings. */
@NullMarked
public enum GunTargetType {

    PLAYERS,
    HOSTILE,
    FRIENDLY,
    NEUTRAL,
    OTHER;

    public static final ObjectList<GunTargetType> ALL = ObjectList.of(values());
    public static final int ALL_MASK = (1 << ALL.size()) - 1;
    public final int mask = 1 << ordinal();
    public final String translationKey = Data_Energistics.id("weapon_platform.targets").toLanguageKey("gui", name().toLowerCase(Locale.ROOT));

    public static GunTargetType of(LivingEntity target) {
        if (target instanceof Player) return PLAYERS;
        if (target instanceof NeutralMob) return NEUTRAL;
        if (target instanceof Enemy) return HOSTILE;
        var category = target.getType().getCategory();
        return category == MobCategory.CREATURE || category == MobCategory.WATER_CREATURE ? FRIENDLY : OTHER;
    }

    /** The player may toggle a single known bit per request. */
    public static boolean validToggle(int bits) {
        return (bits & ALL_MASK) == bits && Integer.bitCount(bits) == 1;
    }

    public boolean selected(int bits) {
        return (bits & mask) != 0;
    }
}
