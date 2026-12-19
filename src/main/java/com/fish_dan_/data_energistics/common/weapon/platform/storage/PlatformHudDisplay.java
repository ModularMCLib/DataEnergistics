package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import it.unimi.dsi.fastutil.ints.IntList;

/** Equipped-platform display switches and fields; visual placement and colors remain client preferences. */
public record PlatformHudDisplay(int visible, IntList fields) {

    private static final int MODULES = HudModule.ALL.size();
    public static final PlatformHudDisplay DEFAULT;
    public static final Codec<PlatformHudDisplay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("visible").forGetter(PlatformHudDisplay::visible),
            Codec.INT.listOf(MODULES, MODULES).<IntList>xmap(IntArrayList::new, values -> values).fieldOf("fields").forGetter(PlatformHudDisplay::fields))
            .apply(instance, PlatformHudDisplay::new));

    static {
        var options = new IntArrayList(MODULES);
        for (var module : HudModule.ALL) options.add(module.fields);
        DEFAULT = new PlatformHudDisplay((1 << MODULES) - 1, options);
    }

    public PlatformHudDisplay {
        fields = new IntImmutableList(fields);
    }

    public boolean tracksTargets(PlatformUnlocks unlocks) {
        return visible(HudModule.TARGETS) && HudModule.TARGETS.available(unlocks);
    }

    public boolean visible(HudModule module) {
        return (visible & 1 << module.ordinal()) != 0;
    }
}
