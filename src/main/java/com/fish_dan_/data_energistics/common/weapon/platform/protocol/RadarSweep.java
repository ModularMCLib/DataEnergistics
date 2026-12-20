package com.fish_dan_.data_energistics.common.weapon.platform.protocol;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ReferenceSet;

/** Two bits per compass sector. A radio return carries no identity, elevation, velocity or exact position. */
public record RadarSweep(long sectors) {

    public static final int DEGREES = 15;
    public static final RadarSweep EMPTY = new RadarSweep(0);
    public static final StreamCodec<RegistryFriendlyByteBuf, RadarSweep> STREAM_CODEC = ByteBufCodecs.VAR_LONG
            .map(RadarSweep::new, RadarSweep::sectors).cast();

    public enum Range {

        NONE,
        FAR,
        MID,
        NEAR;

        private static final Range[] ALL = values();

        private static Range from(double squared) {
            if (squared <= 32 * 32) return NEAR;
            return squared <= 80 * 80 ? MID : FAR;
        }
    }

    public static RadarSweep capture(Player player, ReferenceSet<LivingEntity> echoes) {
        if (echoes.isEmpty()) return EMPTY;
        long sectors = 0;
        for (var entity : echoes) {
            double angle = Math.toDegrees(Math.atan2(entity.getX() - player.getX(), player.getZ() - entity.getZ()));
            int sector = Mth.positiveModulo((int) Math.round(angle / DEGREES), 360 / DEGREES);
            int shift = sector * 2;
            long range = Range.from(player.distanceToSqr(entity)).ordinal();
            if (range > (sectors >>> shift & 3)) sectors = (sectors & ~(3L << shift)) | (range << shift);
        }
        return new RadarSweep(sectors);
    }

    public Range at(int bearing) {
        return Range.ALL[(int) (sectors >>> (bearing / DEGREES * 2) & 3)];
    }
}
