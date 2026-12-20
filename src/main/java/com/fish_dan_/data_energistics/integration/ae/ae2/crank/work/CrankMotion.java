package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

import io.netty.buffer.ByteBuf;

/** Angular displacement and advance, in radians, for the client renderer. */
public record CrankMotion(float angle, float advance) {

    public static final int SYNC_INTERVAL = 4;
    public static final CrankMotion REST = new CrankMotion(0, 0);
    public static final StreamCodec<ByteBuf, CrankMotion> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, CrankMotion::angle, ByteBufCodecs.FLOAT, CrankMotion::advance, CrankMotion::new);

    public boolean valid() {
        return angle >= 0 && angle < Mth.TWO_PI && advance >= 0 && advance <= 0.25F;
    }

    public static final class ClientView {

        private CrankMotion motion = REST;
        private float correction;
        private int ticksSinceUpdate;

        public void update(CrankMotion next) {
            float estimate = getAngle(0);
            correction = motion == REST ? 0 : Mth.wrapDegrees((estimate - next.angle()) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            motion = next;
            ticksSinceUpdate = 0;
        }

        public void tick() {
            if (ticksSinceUpdate < SYNC_INTERVAL + 1) ticksSinceUpdate++;
        }

        public float getAngle(float frame) {
            float age = ticksSinceUpdate + frame;
            return motion.angle() + Math.min(age, SYNC_INTERVAL + 1) * motion.advance() + Math.max(0, 1 - age / 2) * correction;
        }
    }
}
