package com.fish_dan_.data_energistics.common.weapon.platform.storage;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A failed shot returns its withdrawals only to the network that supplied them. */
public record ShotRefund(long frequency, GunAmmunition ammunition, double energy, long amount) {

    public static final Codec<ShotRefund> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("Frequency").forGetter(ShotRefund::frequency),
            GunAmmunition.CODEC.fieldOf("Ammunition").forGetter(ShotRefund::ammunition),
            Codec.DOUBLE.fieldOf("Energy").forGetter(ShotRefund::energy),
            Codec.INT.xmap(Integer::longValue, Long::intValue).fieldOf("Amount").forGetter(ShotRefund::amount)).apply(instance, ShotRefund::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShotRefund> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
