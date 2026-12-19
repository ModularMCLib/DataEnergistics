package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.resources.ResourceLocation;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/** Immutable research result for one chip. Only abilities can be enabled or consume power. */
@NullMarked
public record PlatformUnlocks(int flags) {

    public static final PlatformUnlocks NONE = new PlatformUnlocks(0);
    public static final Codec<PlatformUnlocks> CODEC = Codec.intRange(0, (1 << (PlatformAbility.ALL.size() + Feature.ALL.size())) - 1)
            .xmap(PlatformUnlocks::new, PlatformUnlocks::flags);

    /** Non-ability options follow the ability bits. This combined mask is never persisted. */
    public enum Feature {

        TACTICAL_HUD,
        RADIX_REBOOT,
        EFFECT_SUPPRESSION,
        DISARM_PROTECTION,
        INERTIA_CANCELLATION,
        DOMAIN_EXPANSION,
        RADAR;

        public static final ObjectList<Feature> ALL = ObjectList.of(values());
        public final ResourceLocation research = Data_Energistics.id(name().toLowerCase(Locale.ROOT)).withPrefix("biochip/specialized/weapon_platform/");
        public final int flag = 1 << (PlatformAbility.ALL.size() + ordinal());
    }

    static PlatformUnlocks of(ObjectList<ResourceLocation> research) {
        if (research.isEmpty()) return NONE;
        int flags = 0;
        for (var ability : PlatformAbility.ALL) {
            if (ability.available(research)) flags |= ability.flag;
        }
        for (var feature : Feature.ALL) {
            if (research.contains(feature.research)) flags |= feature.flag;
        }
        return new PlatformUnlocks(flags);
    }

    public int abilities() {
        return flags & PlatformAbility.ALL_MASK;
    }

    public boolean has(PlatformAbility ability) {
        return includes(ability.flag);
    }

    public boolean has(Feature feature) {
        return includes(feature.flag);
    }

    public boolean includes(int required) {
        return (flags & required) == required;
    }
}
