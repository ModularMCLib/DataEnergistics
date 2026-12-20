package com.fish_dan_.data_energistics.client.render.item.sanctifier;

import com.fish_dan_.data_energistics.client.render.item.blade.BladeGripPose;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Grip-based diagonal back mount and an overhead draw arc, in the player's model coordinate system. */
public final class SanctifierCarryPose {

    private SanctifierCarryPose() {}

    public static Matrix4f mounted(Matrix4f body) {
        // Body +Y points down. Keep the blade's +Y diagonal and its +Z cutting edge downward, not into the back.
        return new Matrix4f().translation(-0.49F, body.m31() - 0.32F, 0.395F)
                .rotateZ((float) Math.toRadians(-48)).rotateX(body.m12() * 0.55F).rotateY((float) Math.toRadians(-90))
                .scale(0.72F).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
    }

    public static Matrix4f draw(Matrix4f mount, Matrix4f hand, Matrix4f body, float progress) {
        float bounded = Math.clamp(progress, 0, 1);
        // Clear the head behind the shoulder before bringing the edge forward past the face.
        Matrix4f lifted = new Matrix4f().translation(-0.77F, body.m31() - 0.21F, 0.28F)
                .rotateZ((float) Math.toRadians(-170)).rotateY((float) Math.toRadians(-90))
                .scale(0.72F).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
        Matrix4f forward = new Matrix4f().translation(-0.65F, body.m31() + 0.10F, -0.5F)
                .rotateZ((float) Math.toRadians(-202)).rotateX(-1.30F).rotateY((float) Math.toRadians(-90))
                .scale(0.72F).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
        Matrix4f pose;
        if (bounded <= 0.4F) pose = blend(mount, lifted, smooth(bounded / 0.4F));
        else if (bounded <= 0.7F) pose = blend(lifted, forward, smooth((bounded - 0.4F) / 0.3F));
        else pose = blend(forward, hand, smooth((bounded - 0.7F) / 0.3F));
        Vector3f shoulder = new Vector3f(-5 / 16F, body.m31() + 2 / 16F, 0);
        Vector3f grip = new Vector3f(0, 0, BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
        float reach = hand.transformPosition(new Vector3f(grip)).distance(shoulder);
        Vector3f offset = pose.transformPosition(grip).sub(shoulder).normalize(reach);
        return pose.setTranslation(offset.add(shoulder)).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
    }

    public static Matrix4f firstPerson(float progress, Matrix4f held) {
        float bounded = Math.clamp(progress, 0, 1);
        // Lift alongside the right edge of the view. The tip stays in front of the near plane.
        Matrix4f aboveShoulder = new Matrix4f().translation(1.02F, -0.38F, -0.53F)
                .rotateX((float) Math.PI).rotateZ(3.82F).rotateX(0.55F)
                .scale(held.getScale(new Vector3f()).x).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
        return blend(aboveShoulder, held, smooth(Math.clamp((bounded - 0.35F) / 0.65F, 0, 1)));
    }

    private static Matrix4f blend(Matrix4f start, Matrix4f end, float progress) {
        Vector3f grip = new Vector3f(0, 0, BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
        Vector3f position = start.transformPosition(new Vector3f(grip)).lerp(end.transformPosition(new Vector3f(grip)), progress);
        Quaternionf rotation = start.getUnnormalizedRotation(new Quaternionf()).slerp(end.getUnnormalizedRotation(new Quaternionf()), progress);
        float scale = start.getScale(new Vector3f()).x * (1 - progress) + end.getScale(new Vector3f()).x * progress;
        return new Matrix4f().translation(position).rotate(rotation).scale(scale).translate(0, 0, -BladeGripPose.SANCTIFIER_PRIMARY_GRIP_Z);
    }

    private static float smooth(float value) {
        return value * value * (3 - 2 * value);
    }
}
