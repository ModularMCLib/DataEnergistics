package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Stable waypoints around the wearer. A leg survives camera turns and short movements by the owner. */
final class GunPatrol {

    private static final int SECTORS = 8;
    private static final int LEG_TIMEOUT = 100;
    private final double radius;
    private int sector;
    private Vec3 anchor = Vec3.ZERO;
    private @Nullable Vec3 waypoint;
    private long deadline;

    GunPatrol(int slot) {
        sector = slot * 3 % SECTORS;
        radius = 14 + (slot % 3) * 3;
    }

    boolean active() {
        return waypoint != null;
    }

    void stop() {
        waypoint = null;
        deadline = 0;
    }

    void blocked(long now) {
        waypoint = null;
        deadline = now + 10;
    }

    @Nullable
    Vec3 next(FloatingGunFlight flight, Vec3 owner, Vec3 center, long now) {
        if (waypoint != null) {
            if (now < deadline && anchor.distanceToSqr(owner) < 64 && center.distanceToSqr(waypoint) > 2.25) return waypoint;
            waypoint = null;
        } else if (now < deadline) return null;

        anchor = owner;
        for (int step = 0; step < SECTORS; step++) {
            double angle = sector * (2 * Math.PI / SECTORS);
            double height = 4 + (sector & 1) * 2;
            sector = (sector + 1) % SECTORS;
            double x = Math.cos(angle), z = Math.sin(angle);
            var point = owner.add(radius * x, height, radius * z);
            if (!FlightClearance.canOccupy(flight, point)) {
                point = owner.add(6 * x, 1.5, 6 * z);
                if (!FlightClearance.canOccupy(flight, point)) continue;
            }
            deadline = now + LEG_TIMEOUT;
            waypoint = point;
            return point;
        }
        blocked(now);
        return null;
    }
}
