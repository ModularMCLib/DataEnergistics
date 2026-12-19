package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** A single search for a firing station. Cheap geometry ranks the rings before any world or ballistic queries. */
public final class GunFiringPositions {

    private static final double[] HEIGHTS = { 1.5, 0, 4.5 };
    private static final int BATCH = 12;
    private final ObjectHeapPriorityQueue<Position> candidates = new ObjectHeapPriorityQueue<>(72);

    public GunFiringPositions(Vec3 origin, Vec3 target, double distance, int slot, ObjectList<Vec3> rejected, ObjectList<Vec3> neighbors) {
        Vec3 outward = origin.subtract(target).multiply(1, 0, 1).normalize();
        if (outward.lengthSqr() < .5) outward = new Vec3(0, 0, 1);
        for (int direction = 0; direction < 8; direction++) {
            Vec3 radial = outward.yRot((float) (direction * Math.PI / 4 + (slot - 3.5) * .04));
            for (int ring = 0; ring < 3; ring++) {
                double radius = ring == 2 ? Math.min(2, distance * .3) : distance * (ring == 0 ? 1 : .6);
                Vec3 base = target.add(radial.scale(radius));
                for (int elevation = 0; elevation < HEIGHTS.length; elevation++) {
                    Vec3 point = base.add(0, HEIGHTS[elevation], 0);
                    if (rejected(point, rejected)) continue;
                    double score = origin.distanceToSqr(point) + elevation * 4 + ring * 2 + GunFlightSpacing.penalty(point, neighbors);
                    candidates.enqueue(new Position(point, score));
                }
            }
        }
    }

    /** Prefer a direct flight. Keep the nearest usable firing window for A* when all swept routes are blocked. */
    public @Nullable Vec3 advance(Predicate<Vec3> canFire, Predicate<Vec3> direct) {
        Vec3 nearest = null;
        int windows = 0;
        for (int checked = 0; checked < BATCH && !candidates.isEmpty(); checked++) {
            Vec3 point = candidates.dequeue().point();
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

    private record Position(Vec3 point, double score) implements Comparable<Position> {

        @Override
        public int compareTo(Position other) {
            return Double.compare(score, other.score);
        }
    }
}
