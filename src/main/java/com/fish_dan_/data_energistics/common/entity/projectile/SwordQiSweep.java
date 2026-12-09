package com.fish_dan_.data_energistics.common.entity.projectile;

import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity.Orientation;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

/** One tick of movement for the oriented sword qi box, anchored at its leading face. */
final class SwordQiSweep {

    private static final ObjectList<Vec3> WORLD_AXES = ObjectImmutableList.of(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1));
    private static final double HALF_WIDTH = SwordQiEntity.WIDTH / 2;
    private static final double HALF_HEIGHT = SwordQiEntity.HEIGHT / 2;
    private static final double HALF_DEPTH = SwordQiEntity.DEPTH / 2;
    private static final double EPSILON = 1.0E-7;

    private final Vec3 start;
    private final Vec3 center;
    private final Vec3 movement;
    private final Vec3 halfWidth;
    private final Vec3 halfHeight;
    private final Vec3 halfDepth;
    private final ObjectList<Vec3> axes;
    private final AABB bounds;

    SwordQiSweep(Vec3 start, Vec3 movement, Orientation orientation) {
        this.start = start;
        this.movement = movement;
        this.halfWidth = orientation.lateral().scale(HALF_WIDTH);
        this.halfHeight = orientation.up().scale(HALF_HEIGHT);
        this.halfDepth = orientation.forward().scale(HALF_DEPTH);
        this.center = start.subtract(halfDepth);
        this.axes = separatingAxes(orientation);
        this.bounds = boundsAt(start, orientation).expandTowards(movement).inflate(EPSILON);
    }

    static AABB boundsAt(Vec3 front, Orientation orientation) {
        Vec3 center = front.subtract(orientation.forward().scale(HALF_DEPTH));
        Vec3 extents = absolute(orientation.lateral()).scale(HALF_WIDTH)
                .add(absolute(orientation.up()).scale(HALF_HEIGHT))
                .add(absolute(orientation.forward()).scale(HALF_DEPTH));
        return new AABB(center.subtract(extents), center.add(extents));
    }

    private static Vec3 absolute(Vec3 vector) {
        return new Vec3(Math.abs(vector.x), Math.abs(vector.y), Math.abs(vector.z));
    }

    private static ObjectList<Vec3> separatingAxes(Orientation orientation) {
        var waveAxes = ObjectImmutableList.of(orientation.lateral(), orientation.up(), orientation.forward());
        var axes = new ObjectArrayList<Vec3>(15);
        axes.addAll(WORLD_AXES);
        axes.addAll(waveAxes);
        // Test the face normals and the axes perpendicular to pairs of edges.
        for (Vec3 worldAxis : WORLD_AXES) {
            for (Vec3 waveAxis : waveAxes) {
                Vec3 cross = worldAxis.cross(waveAxis);
                double length = cross.length();
                if (length > EPSILON) axes.add(cross.scale(1 / length));
            }
        }
        return axes;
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

        for (Vec3 axis : axes) {
            double waveExtent = Math.abs(axis.dot(halfWidth)) + Math.abs(axis.dot(halfHeight)) + Math.abs(axis.dot(halfDepth));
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
