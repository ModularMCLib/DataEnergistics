package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** A patrol detour to a coarse radar fix. Navigation never gets a target entity or a firing solution. */
public final class ScoutSearch {

    private static final int VIEWS = 4;
    private final long deadline;
    private Vec3 area;
    private int view;
    private @Nullable Vec3 waypoint;
    @Getter
    private boolean exhausted;

    public ScoutSearch(Vec3 echo, long now) {
        area = estimate(echo);
        deadline = now + 400;
    }

    /** Ignore small movements inside the search area. A moving return cannot extend the time budget. */
    public void update(Vec3 echo) {
        if (area.distanceToSqr(echo) <= 8 * 8) return;
        area = estimate(echo);
        view = 0;
        waypoint = null;
    }

    private static Vec3 estimate(Vec3 echo) {
        return new Vec3((Mth.floor(echo.x) & ~3) + 2, Mth.floor(echo.y) + 0.5, (Mth.floor(echo.z) & ~3) + 2);
    }

    void blocked() {
        waypoint = null;
    }

    @Nullable
    Vec3 next(FloatingGunFlight flight, Vec3 center, long now) {
        if (now < deadline) {
            if (waypoint == null || center.distanceToSqr(waypoint) <= 2.25) waypoint = nextView(flight);
            if (waypoint != null) return waypoint;
        }
        exhausted = true;
        return null;
    }

    private @Nullable Vec3 nextView(FloatingGunFlight flight) {
        while (view < VIEWS) {
            double angle = view++ * Math.PI / 2;
            var point = area.add(5 * Math.cos(angle), 3, 5 * Math.sin(angle));
            if (!FlightClearance.canOccupy(flight, point)) {
                point = point.subtract(0, 3, 0);
                if (!FlightClearance.canOccupy(flight, point)) continue;
            }
            return point;
        }
        return null;
    }
}
