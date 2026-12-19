package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;

public enum GunForm {

    NORMAL("normal", 10, 240, 10),
    SNIPER("sniper", 40, 1600, 30),
    PLASMA("plasma", 20, 800, 18),
    GRENADE("grenade", 30, 480, 15),
    MEDICAL("medical", 10, 240, 13);

    /** Immutable declaration order shared by synced entity data and the client model table. */
    public static final ObjectList<GunForm> ALL = ObjectList.of(values());
    public static final Codec<GunForm> CODEC = Codec.intRange(0, ALL.size() - 1).xmap(ALL::get, GunForm::ordinal);
    private static final Object2ObjectOpenHashMap<ResourceLocation, GunForm> BY_RESEARCH = new Object2ObjectOpenHashMap<>(ALL.size());

    static {
        BY_RESEARCH.defaultReturnValue(NORMAL);
        for (GunForm form : ALL) BY_RESEARCH.put(form.researchId, form);
    }

    public final String id;
    public final int interval;
    public final int energy;
    public final int heat;
    public final ResourceLocation researchId;

    GunForm(String id, int interval, int energy, int heat) {
        this.id = id;
        this.interval = interval;
        this.energy = energy;
        this.heat = heat;
        this.researchId = Data_Energistics.id("floating_gun/form/" + id);
    }

    public static GunForm of(ItemStack stack) {
        var ids = ItemResearchUpgrades.of(stack).ids();
        for (int i = 0; i < ids.size(); i++) {
            GunForm form = BY_RESEARCH.get(ids.get(i));
            if (form != NORMAL) return form;
        }
        return NORMAL;
    }
}
