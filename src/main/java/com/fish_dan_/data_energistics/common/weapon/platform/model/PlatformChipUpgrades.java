package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.shield.ShieldUpgrades;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectList;

public final class PlatformChipUpgrades {

    public static final ResourceLocation ROOT = Data_Energistics.id("biochip/specialized/weapon_platform/root");
    public static final ResourceLocation CAPACITY_I = Data_Energistics.id("biochip/specialized/weapon_platform/capacity_1");
    public static final ResourceLocation CAPACITY_II = Data_Energistics.id("biochip/specialized/weapon_platform/capacity_2");
    public static final ResourceLocation COOLING_I = Data_Energistics.id("biochip/specialized/weapon_platform/cooling_1");
    public static final ResourceLocation COOLING_II = Data_Energistics.id("biochip/specialized/weapon_platform/cooling_2");
    public static final ResourceLocation HUD = Data_Energistics.id("biochip/specialized/weapon_platform/tactical_hud");
    public static final ResourceLocation REBOOT = Data_Energistics.id("biochip/specialized/weapon_platform/radix_reboot");
    public static final ResourceLocation PLATFORM = Data_Energistics.id("biochip/specialized/weapon_platform/floating_gun_platform");
    public static final ResourceLocation EFFECT_SUPPRESSION = Data_Energistics.id("biochip/specialized/weapon_platform/effect_suppression");
    public static final ResourceLocation DISARM_PROTECTION = Data_Energistics.id("biochip/specialized/weapon_platform/disarm_protection");
    public static final ResourceLocation INERTIA_CANCELLATION = Data_Energistics.id("biochip/specialized/weapon_platform/inertia_cancellation");

    public static final PlatformChipUpgrades EMPTY = new PlatformChipUpgrades(ItemResearchUpgrades.EMPTY);

    public final ObjectList<ResourceLocation> research;
    public final int capacity;
    public final double cooling;
    public final int abilities;
    public final ShieldUpgrades shield;

    public PlatformChipUpgrades(ItemResearchUpgrades upgrades) {
        research = upgrades.ids();
        capacity = capacity(research);
        cooling = 0.5 * (1 + (research.contains(COOLING_I) ? 0.2 : 0) + (research.contains(COOLING_II) ? 0.2 : 0));
        int flags = 0;
        for (var ability : PlatformAbility.ALL) {
            if (ability.available(research)) flags |= ability.flag;
        }
        abilities = flags;
        shield = ShieldUpgrades.of(research);
    }

    public boolean has(PlatformAbility ability) {
        return (abilities & ability.flag) != 0;
    }

    public static int capacity(ObjectList<ResourceLocation> ids) {
        return 2 + (ids.contains(CAPACITY_I) ? 2 : 0) + (ids.contains(CAPACITY_II) ? 2 : 0) + (ids.contains(PLATFORM) ? 2 : 0);
    }
}
