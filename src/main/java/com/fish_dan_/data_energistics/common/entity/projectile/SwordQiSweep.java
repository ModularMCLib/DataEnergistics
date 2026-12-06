package com.fish_dan_.data_energistics.common.entity.projectile;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One tick of movement for the horizontal sword qi box, anchored at its leading face. */
final class SwordQiSweep {

    private static final Vec3 WORLD_X = new Vec3(1, 0, 0);
    private static final Vec3 WORLD_Y = new Vec3(0, 1, 0);
    private static final Vec3 WORLD_Z = new Vec3(0, 0, 1);
    private static final double HALF_WIDTH = SwordQiEntity.WIDTH / 2;
    private static final double HALF_HEIGHT = SwordQiEntity.HEIGHT / 2;
    private static final double HALF_DEPTH = SwordQiEntity.DEPTH / 2;
    private static final double EPSILON = 1.0E-7;

    private final Vec3 start;
    private final Vec3 center;
    private final Vec3 movement;
    private final Vec3 halfWidth;
    private final Vec3 halfDepth;
    private final Vec3[] axes;
    private final AABB bounds;

    SwordQiSweep(Vec3 start, Vec3 movement, Vec3 lateral) {
        this.start = start;
        this.movement = movement;
        Vec3 forward = new Vec3(-lateral.z, 0, lateral.x);
        this.halfWidth = lateral.scale(HALF_WIDTH);
        this.halfDepth = forward.scale(HALF_DEPTH);
        this.center = start.subtract(halfDepth);
        this.axes = new Vec3[] { WORLD_X, WORLD_Y, WORLD_Z, lateral, forward };
        this.bounds = boundsAt(start, lateral).expandTowards(movement).inflate(EPSILON);
    }

    static AABB boundsAt(Vec3 front, Vec3 lateral) {
        double centerX = front.x + lateral.z * HALF_DEPTH;
        double centerZ = front.z - lateral.x * HALF_DEPTH;
        double extentX = Math.abs(lateral.x) * HALF_WIDTH + Math.abs(lateral.z) * HALF_DEPTH;
        double extentZ = Math.abs(lateral.z) * HALF_WIDTH + Math.abs(lateral.x) * HALF_DEPTH;
        return new AABB(centerX - extentX, front.y - HALF_HEIGHT, centerZ - extentZ,
                centerX + extentX, front.y + HALF_HEIGHT, centerZ + extentZ);
    }

    AABB bounds() {
        return bounds;
    }

    Vec3 positionAt(double fraction) {
        return start.add(movement.scale(fraction));
    }

    /** Returns the first contact in [0, 1], or infinity when the moving box misses the target. */
    double firstContact(AABB target) {
        Vec3 offset = target.getCenter().subtract(center);
        double enter = 0;
        double leave = 1;

        // Both boxes share the vertical axis, so their horizontal edges supply the remaining separating axes.
        for (Vec3 axis : axes) {
            double waveExtent = Math.abs(axis.dot(halfWidth)) + Math.abs(axis.dot(halfDepth)) + Math.abs(axis.y) * HALF_HEIGHT;
            double boxExtent = (Math.abs(axis.x) * target.getXsize() + Math.abs(axis.y) * target.getYsize() + Math.abs(axis.z) * target.getZsize()) / 2;
            double extent = waveExtent + boxExtent;
            double projectedOffset = axis.dot(offset);
            double velocity = axis.dot(movement);
            if (Math.abs(velocity) < EPSILON) {
                if (Math.abs(projectedOffset) >= extent) return Double.POSITIVE_INFINITY;
                continue;
            }
            double near = (projectedOffset - extent) / velocity;
            double far = (projectedOffset + extent) / velocity;
            enter = Math.max(enter, Math.min(near, far));
            leave = Math.min(leave, Math.max(near, far));
            if (enter > leave) return Double.POSITIVE_INFINITY;
        }
        return leave > 0 ? enter : Double.POSITIVE_INFINITY;
    }
}
