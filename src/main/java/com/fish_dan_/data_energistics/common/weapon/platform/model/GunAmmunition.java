package com.fish_dan_.data_energistics.common.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DataFlowKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DataKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.EchoKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.StellarFluxKey;

import appeng.api.stacks.AEKey;

import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

public enum GunAmmunition {

    AE(null, 0, 0x82F3EC),
    BINARY(DataKey.of(), 1, 0x79F494),
    DATA_FLOW(DataFlowKey.of(), 100, 0x45DFF8),
    STELLAR(StellarFluxKey.of(), 100, 0xFFC44F),
    ECHO(EchoKey.of(), 5, 0xBA83FA);

    public static final ObjectList<GunAmmunition> ALL = ObjectList.of(values());
    public static final ObjectList<Supply> SPECIAL;
    public static final Codec<GunAmmunition> CODEC = Codec.INT.xmap(ALL::get, GunAmmunition::ordinal);

    static {
        var supplies = new ObjectArrayList<Supply>();
        for (var ammo : ALL) {
            if (ammo.key != null) supplies.add(new Supply(ammo, ammo.key));
        }
        SPECIAL = new ObjectImmutableList<>(supplies);
    }

    /** Only rounds backed by an AE key have an inventory count and a selectable icon. */
    public record Supply(GunAmmunition ammunition, AEKey key) {}

    public final ResourceLocation id;
    public final String tooltipKey;
    public final String hudKey;
    public final @Nullable AEKey key;
    public final long amount;
    public final int color;

    GunAmmunition(@Nullable AEKey key, long amount, int color) {
        id = Data_Energistics.id(name().toLowerCase(Locale.ROOT));
        var label = id.withPrefix("weapon_platform/ammunition/");
        tooltipKey = Util.makeDescriptionId("gui", label);
        hudKey = Util.makeDescriptionId("hud", label);
        this.key = key;
        this.amount = amount;
        this.color = color;
    }
}
