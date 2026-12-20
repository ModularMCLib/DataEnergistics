package com.fish_dan_.data_energistics.client.render.item.sanctifier;

import com.fish_dan_.data_energistics.client.render.item.blade.BladeGripPose;
import com.fish_dan_.data_energistics.client.render.item.blade.animation.BladeAttackMotion;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeSwing;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeWeapon;

import net.minecraft.util.Mth;

import org.joml.Matrix4f;

/** The synchronized execution holds at phase 18 while charging and resolves damage at phase 26. */
public final class SanctifierExecutionPose {

    private static final BladeSwing SWING = BladeSwing.HEAVY;

    private SanctifierExecutionPose() {}

    public static Matrix4f sample(float tick, Matrix4f rest) {
        return BladeGripPose.primary(rest).transform(motion(tick), new Matrix4f());
    }

    public static Matrix4f motion(float phase) {
        return BladeAttackMotion.sample(BladeWeapon.SANCTIFIER, SWING, swingTick(phase));
    }

    /** Keep the entire cut at its normal speed and fit the return into the last two ticks. */
    static float swingTick(float phase) {
        if (phase < 25) return Math.min(1, phase / 12) * (SWING.impactTick() - 1);
        if (phase < 28) return SWING.impactTick() + phase - 26;
        return Mth.lerp(Math.min(1, (phase - 28) * 0.5F), SWING.repeatTick() - 0.5F, SWING.duration());
    }
}
