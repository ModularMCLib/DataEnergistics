package com.fish_dan_.data_energistics.integration.ae.ae2.crank;

import com.fish_dan_.data_energistics.common.block.machine.WoodenCrankBlock;
import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import appeng.api.orientation.BlockOrientation;
import appeng.api.orientation.RelativeSide;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Shared model-space geometry for the four spinning arms, attachment rays and work positions. */
public final class CrankRodGeometry {

    public static final int ARM_COUNT = 4;
    public static final int ARM_MASK = (1 << ARM_COUNT) - 1;
    public static final int MAX_BLOCK_EXTENSION = 1;
    private static final float HANDLE_END = 6 / 16.0F;
    private static final float GRIP_END = HANDLE_END + 1;
    private static final float ARM_HEIGHT = 2 / 16.0F;
    // Leave enough rod beyond the midpoint of the palms for the outer hand.
    private static final float GRIP_CENTER = GRIP_END - 4 / 16.0F;
    private static final float SHOULDER_HEIGHT = 22 * DollEntity.MODEL_SCALE / 16;
    private static final float PALM_REACH = 9 * DollEntity.MODEL_SCALE / 16;
    private static final float CONTACT_OFFSET = 0.05F;
    private static final double HALF_WIDTH = 1 / 16.0;
    // Keep the turn rate tied to the tip and a full arm length, independent of the grip pose.
    public static final double TURN_RADIUS = Math.hypot(GRIP_END, 12 * DollEntity.MODEL_SCALE / 16);

    // Centered on the shaft and expressed in the frame of the +X arm.
    private static final AABB MOUNT = new AABB(-2 * HALF_WIDTH, -0.5, -2 * HALF_WIDTH, 2 * HALF_WIDTH, -5 / 16.0, 2 * HALF_WIDTH);
    private static final AABB SHAFT = new AABB(-HALF_WIDTH, -5 / 16.0, -HALF_WIDTH, HALF_WIDTH, ARM_HEIGHT + HALF_WIDTH, HALF_WIDTH);
    private static final AABB HANDLE = armBox(HALF_WIDTH + 0.002, HANDLE_END, HALF_WIDTH);
    private static final AABB ROD = armBox(HANDLE_END, GRIP_END, HALF_WIDTH);
    private static final AABB COLLAR = armBox(HANDLE_END, HANDLE_END + 3 / 16.0, 2 * HALF_WIDTH);

    private final Vec3 center;
    private final Quaternionf rotation;

    public CrankRodGeometry(WoodenCrankBlockEntity crank, float radians) {
        center = crank.getBlockPos().getCenter();
        rotation = WoodenCrankBlock.modelRotation(BlockOrientation.get(crank)).rotateY(radians);
    }

    public static boolean horizontal(WoodenCrankBlockEntity crank) {
        return BlockOrientation.get(crank).getSide(RelativeSide.FRONT).getAxis() == Direction.Axis.Y;
    }

    public static float armAngle(int arm) {
        return arm * Mth.HALF_PI;
    }

    public Vec3 floorProbe(int arm, float scale) {
        return world(arm, PALM_REACH * scale + CONTACT_OFFSET);
    }

    public Vec3 stand(int arm, double feetY, float offset) {
        Vec3 foot = world(arm, offset);
        return new Vec3(foot.x, feetY, foot.z);
    }

    /** Aim the palms at the near face of the rod, including when the crank hangs upside down. */
    public static @Nullable Stance stance(double gripHeight, float scale) {
        double delta = gripHeight - SHOULDER_HEIGHT * scale;
        double rise = delta - Mth.clamp(delta, -CONTACT_OFFSET, CONTACT_OFFSET);
        double reach = PALM_REACH * scale;
        if (Math.abs(rise) >= reach) return null;
        double forward = Math.sqrt(reach * reach - rise * rise);
        return new Stance((float) forward + CONTACT_OFFSET, (float) -Math.atan2(forward, -rise));
    }

    public record Stance(float offset, float armPitch) {}

    public Vec3 grip(int arm) {
        return world(arm, 0);
    }

    public @Nullable Hit hit(Vec3 start, Vec3 end, int rods) {
        Vec3 localStart = local(start);
        Vec3 localEnd = local(end);
        double nearest = Math.min(distance(MOUNT, localStart, localEnd), distance(SHAFT, localStart, localEnd));
        Hit hit = null;
        for (int arm = 0; arm < ARM_COUNT; arm++) {
            Vec3 from = inArm(localStart, arm);
            Vec3 to = inArm(localEnd, arm);
            boolean attached = (rods & (1 << arm)) != 0;
            double rodDistance = attached ? Math.min(distance(ROD, from, to), distance(COLLAR, from, to)) : Double.POSITIVE_INFINITY;
            double handleDistance = distance(HANDLE, from, to);
            double candidate = Math.min(rodDistance, handleDistance);
            if (candidate < nearest) {
                hit = new Hit(arm, candidate, rodDistance <= handleDistance);
                nearest = candidate;
            }
        }
        return hit;
    }

    private Vec3 world(int arm, float offset) {
        var point = new Vector3f(GRIP_CENTER, ARM_HEIGHT, offset).rotateY(armAngle(arm)).rotate(rotation);
        return center.add(point.x, point.y, point.z);
    }

    private Vec3 local(Vec3 point) {
        var result = rotation.transformInverse(point.subtract(center).toVector3f());
        return new Vec3(result.x, result.y, result.z);
    }

    private static Vec3 inArm(Vec3 point, int arm) {
        return switch (arm) {
            case 0 -> point;
            case 1 -> new Vec3(-point.z, point.y, point.x);
            case 2 -> new Vec3(-point.x, point.y, -point.z);
            case 3 -> new Vec3(point.z, point.y, -point.x);
            default -> throw new IndexOutOfBoundsException(arm);
        };
    }

    private static double distance(AABB box, Vec3 from, Vec3 to) {
        var hit = box.clip(from, to);
        return hit.isPresent() ? from.distanceToSqr(hit.get()) : Double.POSITIVE_INFINITY;
    }

    private static AABB armBox(double start, double end, double halfWidth) {
        return new AABB(start, ARM_HEIGHT - halfWidth, -halfWidth, end, ARM_HEIGHT + halfWidth, halfWidth);
    }

    public record Hit(int arm, double distance, boolean rod) {}
}
