package com.fish_dan_.data_energistics.integration.ae.ae2.crank;

import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;
import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class CrankRodGeometry {

    public static final double OFFSET_Y = -2 / 16.0;
    public static final double OFFSET_Z = -2 / 16.0;
    private static final double HANDLE_END = 14 / 16.0;
    private static final double STANCE_OFFSET = 0.36;
    private static final double AXIS_Y = 8 / 16.0;
    private static final double AXIS_Z = 6 / 16.0;
    private static final double HALF_WIDTH = 1 / 16.0;
    private static final AABB AXLE = new AABB(7 / 16.0, 7 / 16.0, 7 / 16.0, 9 / 16.0, 9 / 16.0, 13 / 16.0);
    private static final AABB HANDLE = shaftBox(9.125 / 16.0, HANDLE_END, HALF_WIDTH);

    private final Vec3 center;
    private final Quaternionf rotation;

    public CrankRodGeometry(CrankBlockEntity crank, float radians) {
        this.center = crank.getBlockPos().getCenter();
        this.rotation = new Quaternionf(BlockOrientation.get(crank).getQuaternion()).rotateZ(radians);
    }

    public static boolean horizontal(CrankBlockEntity crank) {
        return BlockOrientation.get(crank).getSide(RelativeSide.FRONT).getAxis() == Direction.Axis.Y;
    }

    public static float angle(CrankBlockEntity crank, float frame) {
        var access = (CrankRodAccess) crank;
        return access.nativeAngle(frame) + access.workAngle(frame);
    }

    public static double pathRadius(int segment) {
        return Math.hypot(HANDLE_END + segment - 0.5, STANCE_OFFSET);
    }

    public Vec3 stand(int segment, double feetY) {
        var feet = rotation.transform(new Vector3f((float) (HANDLE_END + segment - 0.5),
                (float) (AXIS_Y - 0.5 - STANCE_OFFSET), (float) (AXIS_Z - 0.5)));
        return new Vec3(center.x + feet.x(), feetY, center.z + feet.z());
    }

    public Vec3 grip(int segment) {
        var rotated = rotation.transform(new Vector3f((float) (HANDLE_END + segment - 0.5),
                (float) (AXIS_Y - 0.5), (float) (AXIS_Z - 0.5)));
        return center.add(rotated.x(), rotated.y(), rotated.z());
    }

    public double hitDistance(Vec3 start, Vec3 end, int rods) {
        Vec3 from = local(start);
        Vec3 to = local(end);
        double tip = HANDLE_END + rods;
        var target = rods == 0 ? HANDLE : shaftBox(tip - 3 / 16.0, tip + 0.01, HALF_WIDTH);
        var hit = target.clip(from, to);
        if (hit.isEmpty()) return Double.POSITIVE_INFINITY;

        double distance = from.distanceToSqr(hit.get());
        if (before(from, to, AXLE, distance)) return Double.POSITIVE_INFINITY;
        // A click along the length of a rod must reach the terminal end first.
        if (rods > 0) {
            if (before(from, to, HANDLE, distance)) return Double.POSITIVE_INFINITY;
            for (int segment = 1; segment <= rods; segment++) {
                double joint = HANDLE_END + segment - 1;
                double bodyEnd = Math.min(joint + 1, tip - 3 / 16.0);
                if (before(from, to, shaftBox(joint, bodyEnd, HALF_WIDTH), distance) || before(from, to, shaftBox(joint, joint + 3 / 16.0, 2 * HALF_WIDTH), distance)) {
                    return Double.POSITIVE_INFINITY;
                }
            }
        }
        return distance;
    }

    private Vec3 local(Vec3 point) {
        var raw = point.subtract(center).toVector3f();
        var result = rotation.transformInverse(raw);
        return new Vec3(result.x() + 0.5, result.y() + 0.5, result.z() + 0.5);
    }

    private static boolean before(Vec3 from, Vec3 to, AABB geometry, double distance) {
        var hit = geometry.clip(from, to);
        return hit.isPresent() && from.distanceToSqr(hit.get()) + 1e-6 < distance;
    }

    private static AABB shaftBox(double start, double end, double halfWidth) {
        return new AABB(start, AXIS_Y - halfWidth, AXIS_Z - halfWidth,
                end, AXIS_Y + halfWidth, AXIS_Z + halfWidth);
    }
}
