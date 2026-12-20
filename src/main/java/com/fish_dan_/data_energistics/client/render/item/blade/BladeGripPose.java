package com.fish_dan_.data_energistics.client.render.item.blade;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Actual OBJ grip centers and a skin-arm frame whose palm remains on the blade throughout an animation. */
public final class BladeGripPose {

    public static final float SANCTIFIER_PRIMARY_GRIP_Z = -0.085F;
    public static final float SANCTIFIER_SECONDARY_GRIP_Z = -0.02057875F;
    // Light saber OBJ coordinates are centered by ItemRenderer before its display transform is applied.
    public static final float LIGHT_SABER_GRIP_X = 0.000060625F;
    public static final float LIGHT_SABER_GRIP_Y = -0.23F;
    public static final float LIGHT_SABER_GRIP_Z = -0.02057875F;
    // Keep the pommel clear of the wrist, with the grip half a pixel inside the fist.
    private static final float PALM_Y = 9.5F / 16;
    private static final float ARM_REACH = PALM_Y + 2 / 16F;
    private static final float FORWARD_REACH = 0.75F;
    private static final float LATERAL_REACH = (float) Math.sqrt(1 - FORWARD_REACH * FORWARD_REACH);

    private final Matrix4f rest;
    private final Vector3f grip;
    private final Vector3f shoulder;
    private final float reach;
    private final boolean left;
    private final boolean firstPerson;

    BladeGripPose(Matrix4f hand, Vector3f grip, Vector3f shoulder, boolean left, boolean firstPerson) {
        this.rest = new Matrix4f(hand).translate(grip);
        this.grip = grip;
        this.shoulder = shoulder;
        this.left = left;
        this.firstPerson = firstPerson;
        this.reach = firstPerson ? ARM_REACH : rest.getTranslation(new Vector3f()).distance(shoulder);
    }

    public static BladeGripPose saber(Matrix4f hand, boolean left) {
        return new BladeGripPose(hand, new Vector3f(LIGHT_SABER_GRIP_X, LIGHT_SABER_GRIP_Y, LIGHT_SABER_GRIP_Z), armRoot(left), left, true);
    }

    public static BladeGripPose primary(Matrix4f hand) {
        return new BladeGripPose(hand, new Vector3f(0, 0, SANCTIFIER_PRIMARY_GRIP_Z), armRoot(false), false, true);
    }

    public static Matrix4f secondary(Matrix4f hand) {
        return new BladeGripPose(hand, new Vector3f(0, 0, SANCTIFIER_SECONDARY_GRIP_Z), armRoot(true), true, true).transform(null, hand);
    }

    private static Vector3f armRoot(boolean left) {
        return new Vector3f(left ? -0.56F : 0.56F, -0.80F, -0.44F);
    }

    /** The mesh, palm and trail all use the same reachable grip. Never scale the sword to fit the arm. */
    public Matrix4f transform(@Nullable Matrix4f motion, Matrix4f result) {
        result.set(rest);
        if (motion != null) {
            if (left) result.scale(-1, 1, 1);
            result.mul(motion);
            if (left) result.scale(-1, 1, 1);
        }
        float dx = result.m30() - shoulder.x;
        float dy = result.m31() - shoulder.y;
        float dz = result.m32() - shoulder.z;
        float length = Vector3f.length(dx, dy, dz);
        if (!firstPerson && dx == 0 && dy == 0) {
            // A resource pack can put the grip on the shoulder axis, where lateral direction is undefined.
            result.setTranslation(shoulder.x, shoulder.y, shoulder.z - reach);
        } else if (!firstPerson && -dz < length * FORWARD_REACH) {
            // A rigid player arm cannot fold across the chest. Keep the elbow pointed forward
            // and project lateral motion onto the remaining part of the shoulder's reach.
            float lateral = reach * LATERAL_REACH / Vector3f.length(dx, dy, 0);
            result.setTranslation(shoulder.x + dx * lateral, shoulder.y + dy * lateral, shoulder.z - reach * FORWARD_REACH);
        } else if (!firstPerson || length > reach) {
            float ratio = reach / length;
            result.setTranslation(shoulder.x + dx * ratio, shoulder.y + dy * ratio, shoulder.z + dz * ratio);
        }
        return result.translate(-grip.x, -grip.y, -grip.z);
    }

    /** Uses camera coordinates; the arm keeps player scale while the blade may have a separate uniform scale. */
    public static Matrix4f firstPersonArm(Matrix4f grip, boolean left, boolean slim) {
        Vector3f palm = grip.getTranslation(new Vector3f());
        Vector3f forearm = new Vector3f(palm).sub(armRoot(left)).normalize();
        // When the blade points along the arm its projected length tends to zero. Ease the wrist
        // back to neutral there so crossing the arm axis cannot flip the skin through half a turn.
        Vector3f blade = grip.transformDirection(new Vector3f(0, 1, 0)).normalize();
        blade.fma(-blade.dot(forearm), forearm);
        Vector3f across = new Vector3f(-1, 0, 0).fma(forearm.x, forearm).normalize();
        across.fma(1.5F * across.dot(blade), blade).normalize();
        Vector3f normal = new Vector3f(across).cross(forearm);
        Quaternionf rotation = new Matrix4f().m00(across.x).m01(across.y).m02(across.z)
                .m10(forearm.x).m11(forearm.y).m12(forearm.z)
                .m20(normal.x).m21(normal.y).m22(normal.z).getNormalizedRotation(new Quaternionf());
        float palmX = (left ? 1 : -1) * (slim ? 0.03125F : 0.0625F);
        return new Matrix4f().translation(palm).rotate(rotation).translate(-palmX, -PALM_Y, 0);
    }
}
