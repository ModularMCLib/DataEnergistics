package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Heat and shot cooldown travel with the gun so moving it between platforms cannot reset either. */
public record GunThermalState(double heat, long updatedAt, long readyAt, boolean overheated) {

    public static final GunThermalState COLD = new GunThermalState(0, 0, 0, false);
    public static final Codec<GunThermalState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("heat").forGetter(GunThermalState::heat),
            Codec.LONG.fieldOf("updated_at").forGetter(GunThermalState::updatedAt),
            Codec.LONG.fieldOf("ready_at").forGetter(GunThermalState::readyAt),
            Codec.BOOL.fieldOf("overheated").forGetter(GunThermalState::overheated)).apply(instance, GunThermalState::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GunThermalState> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    /** Reuse the component until cooling actually changes it. Overheat clears only at zero. */
    public GunThermalState cooled(long now, double cooling) {
        if (heat == 0 || now <= updatedAt) return this;
        if (overheated) cooling /= 0.6 * 2.3;
        double remaining = Math.max(0, heat - (now - updatedAt) * cooling);
        return new GunThermalState(remaining, now, readyAt, overheated && remaining > 0);
    }

    public GunThermalState fired(long now, GunForm form) {
        double next = heat + form.heat;
        return new GunThermalState(Math.min(100, next), now, now + form.interval, next >= 100);
    }
}
