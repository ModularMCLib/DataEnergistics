package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.function.BiPredicate;

/** One drone's pending search and waypoints. The owner decides how to respond to an unreachable goal. */
@RequiredArgsConstructor
public final class FlightRoute {

    private final BiPredicate<Vec3, Vec3> clear;
    private @Nullable FlightPathSearch search;
    private ObjectList<Vec3> path = ObjectList.of();
    private Vec3 goal = Vec3.ZERO;
    private int waypoint;
    private long retryAt;

    /** Returns the next waypoint, the current center while waiting, or null once per failed search. */
    public @Nullable Vec3 next(Vec3 center, Vec3 destination, long now) {
        if (clear.test(center, destination)) {
            cancel();
            return destination;
        }
        if (goal.distanceToSqr(destination) > 9) cancel();
        if (search != null) {
            if (!search.isComplete()) return center;
            path = search.getResult();
            search = null;
            if (path.isEmpty()) {
                retryAt = now + 20;
                return null;
            }
        }
        while (waypoint < path.size() && center.distanceToSqr(path.get(waypoint)) < .25) waypoint++;
        if (waypoint < path.size()) {
            int last = Math.min(waypoint + 4, path.size() - 1);
            for (int index = last; index >= waypoint; index--) {
                Vec3 next = path.get(index);
                if (clear.test(center, next)) {
                    waypoint = index;
                    return next;
                }
            }
        }
        if (now >= retryAt) {
            path = ObjectList.of();
            waypoint = 0;
            goal = destination;
            search = new FlightPathSearch(center, goal, clear);
            FlightPathScheduler.submit(search);
        }
        return center;
    }

    /** Invalidate both queued work and completed paths when changing commands or relocating the drone. */
    public void cancel() {
        if (search != null) search.cancel();
        search = null;
        path = ObjectList.of();
        waypoint = 0;
        retryAt = 0;
    }
}
