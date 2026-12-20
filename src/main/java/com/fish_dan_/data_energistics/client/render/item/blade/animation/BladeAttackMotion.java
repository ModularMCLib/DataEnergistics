package com.fish_dan_.data_energistics.client.render.item.blade.animation;

import com.fish_dan_.data_energistics.common.item.powered.blade.BladeSwing;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeWeapon;

import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The grip leads a short cut. The blade turns through the aim point with its +Z edge leading. */
public final class BladeAttackMotion {

    // Both OBJ hand transforms use the same guard. Convert the cutting plane back to grip space.
    private static final Quaternionf VIEW_TO_GRIP = new Quaternionf().rotationX(Mth.PI)
            .rotateZ(106.975499F * Mth.DEG_TO_RAD).invert();
    private static final Stroke FOREHAND = new Stroke(151, 61, 24);
    private static final Stroke BACKHAND = new Stroke(12, 66, -18);
    private static final Stroke DIAGONAL = new Stroke(-136, 68, 20);
    private static final Stroke HEAVY = new Stroke(-112, 73, 23);

    private BladeAttackMotion() {}

    public static Matrix4f sample(BladeWeapon weapon, BladeSwing swing, float tick) {
        return sample(weapon, swing, tick, null);
    }

    static Matrix4f sample(BladeWeapon weapon, BladeSwing swing, float tick, @Nullable Matrix4f precedingPose) {
        float start = cutStart(swing);
        if (tick < start) {
            float raised = (float) Mth.smoothstep(Math.min(1, tick / (start * 0.86F)));
            return blend(precedingPose == null ? new Matrix4f() : precedingPose, cut(weapon, swing, 0), raised);
        }
        float recovery = swing.repeatTick() - 0.5F;
        if (tick < recovery) return cut(weapon, swing, fraction(swing, tick));
        float progress = (float) Mth.smoothstep((tick - recovery) / (swing.duration() - recovery));
        return blend(cut(weapon, swing, 1), new Matrix4f(), progress);
    }

    static float cutStart(BladeSwing swing) {
        // The reference blade clips cross the arc in two 24 fps frames. Keep the lighter cut a little faster.
        return swing.impactTick() - (swing == BladeSwing.HEAVY ? 0.85F : 0.72F);
    }

    /** The hand and tip trail cross the middle of the arc at the server's impact tick. */
    static float fraction(BladeSwing swing, float tick) {
        float half = swing.impactTick() - cutStart(swing);
        float t = Math.clamp((tick - swing.impactTick()) / half, -1, 1);
        return 0.5F + t * (1 - 0.5F * Math.abs(t));
    }

    /** Grip-local stroke sample used by the tip trail, from backswing (0) to follow-through (1). */
    public static Matrix4f cut(BladeWeapon weapon, BladeSwing swing, float fraction) {
        Stroke stroke = switch (swing) {
            case FOREHAND -> FOREHAND;
            case BACKHAND -> BACKHAND;
            case DIAGONAL -> DIAGONAL;
            case HEAVY -> HEAVY;
        };
        float angle = (2 * fraction - 1) * stroke.halfArc;
        float reach = weapon == BladeWeapon.SANCTIFIER ? 0.34F : 0.28F;
        float lead = reach * Mth.sin(angle + 0.18F);
        float extension = swing == BladeSwing.HEAVY ? 0.34F : 0.24F;
        Vector3f hand = VIEW_TO_GRIP.transform(new Vector3f(-0.36F + stroke.x * lead,
                0.12F + stroke.y * lead, 0.23F - extension * Mth.cos(angle)));
        // Cant the wrist's rotation axis so the arc has curvature even when viewed along the blade.
        // The two cant rotations cancel at contact and the cutting edge stays tangent to the stroke.
        Quaternionf rotation = new Quaternionf(VIEW_TO_GRIP)
                .rotateY(0.16F).rotateX(0.18F).rotateZ(stroke.tilt)
                .rotateX(-stroke.cant).rotateY(-angle).rotateX(stroke.cant)
                .rotateX(-Mth.HALF_PI).rotateY(Mth.HALF_PI);
        return new Matrix4f().translation(hand).rotate(rotation);
    }

    /**
     * Interpolate the blade direction separately from wrist roll. A shortest-path rotation of the
     * entire hand can swing the point behind the shoulder when the next cut reverses the edge.
     */
    private static Matrix4f blend(Matrix4f from, Matrix4f to, float progress) {
        Vector3f start = from.getColumn(1, new Vector3f());
        Vector3f end = to.getColumn(1, new Vector3f());
        Quaternionf roll = aim(start).conjugate().mul(from.getNormalizedRotation(new Quaternionf()));
        roll.slerp(aim(end).conjugate().mul(to.getNormalizedRotation(new Quaternionf())), progress);
        Vector3f direction = start.lerp(end, progress);
        direction.z += 1.4F * progress * (1 - progress);
        Vector3f position = from.getTranslation(new Vector3f()).lerp(to.getTranslation(new Vector3f()), progress);
        return new Matrix4f().translation(position).rotate(aim(direction).mul(roll));
    }

    private static Quaternionf aim(Vector3f direction) {
        return new Quaternionf().rotationTo(0, 0, 1, direction.x, direction.y, direction.z);
    }

    private record Stroke(float tilt, float halfArc, float cant, float x, float y) {

        private Stroke(float tilt, float halfArc, float cant) {
            this(tilt * Mth.DEG_TO_RAD, halfArc * Mth.DEG_TO_RAD, cant * Mth.DEG_TO_RAD,
                    Mth.cos(tilt * Mth.DEG_TO_RAD), Mth.sin(tilt * Mth.DEG_TO_RAD));
        }
    }
}
