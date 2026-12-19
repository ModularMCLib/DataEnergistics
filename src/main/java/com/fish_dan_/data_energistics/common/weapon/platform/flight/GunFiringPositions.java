package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.doubles.DoubleHeapSemiIndirectPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** A single search for a firing station. Cheap geometry ranks the rings before any world or ballistic queries. */
public final class GunFiringPositions {

    private static final double[] HEIGHTS = { 1.5, 0, 4.5 };
    private static final int BATCH = 12;
    private static final int DIRECTIONS = 8;
    private static final int RINGS = 3;
    private final Vec3[] points = new Vec3[DIRECTIONS * RINGS * HEIGHTS.length];
    private final DoubleHeapSemiIndirectPriorityQueue candidates;

    public GunFiringPositions(Vec3 origin, Vec3 target, double distance, int slot, ObjectList<Vec3> rejected, ObjectList<Vec3> neighbors) {
        double[] scores = new double[points.length];
        candidates = new DoubleHeapSemiIndirectPriorityQueue(scores);
        Vec3 outward = origin.subtract(target).multiply(1, 0, 1).normalize();
        if (outward.lengthSqr() < .5) outward = new Vec3(0, 0, 1);
        for (int direction = 0; direction < DIRECTIONS; direction++) {
            Vec3 radial = outward.yRot((float) (direction * Math.PI / 4 + (slot - 3.5) * .04));
            for (int ring = 0; ring < RINGS; ring++) {
                double radius = ring == 2 ? Math.min(2, distance * .3) : distance * (ring == 0 ? 1 : .6);
                double x = target.x + radial.x * radius;
                double z = target.z + radial.z * radius;
                for (int elevation = 0; elevation < HEIGHTS.length; elevation++) {
                    Vec3 point = new Vec3(x, target.y + HEIGHTS[elevation], z);
                    if (rejected(point, rejected)) continue;
                    int index = candidates.size();
                    points[index] = point;
                    scores[index] = origin.distanceToSqr(point) + elevation * 4 + ring * 2 + GunFlightSpacing.penalty(point, neighbors);
                    candidates.enqueue(index);
                }
            }
        }
    }

    /** Prefer a direct flight. Keep the nearest usable firing window for A* when all swept routes are blocked. */
    public @Nullable Vec3 advance(Predicate<Vec3> canFire, Predicate<Vec3> direct) {
        Vec3 nearest = null;
        int windows = 0;
        for (int checked = 0; checked < BATCH && !candidates.isEmpty(); checked++) {
            Vec3 point = points[candidates.dequeue()];
            if (!canFire.test(point)) continue;
            if (direct.test(point)) return point;
            if (nearest == null) nearest = point;
            if (++windows == 6) break;
        }
        return nearest;
    }

    public boolean exhausted() {
        return candidates.isEmpty();
    }

    private static boolean rejected(Vec3 point, ObjectList<Vec3> rejected) {
        for (int i = 0; i < rejected.size(); i++) if (point.distanceToSqr(rejected.get(i)) < 4) return true;
        return false;
    }
}
