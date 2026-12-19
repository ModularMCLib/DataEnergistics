package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

/** Local clearance between airframes, including the next few ticks of converging motion. */
@NullMarked
public final class GunFlightSpacing {

    private static final double CLEARANCE = 2.4;
    private static final EntityTypeTest<Entity, FloatingGunFlight> DRONES = EntityTypeTest.forClass(FloatingGunFlight.class);
    private final ObjectArrayList<FloatingGunFlight> nearby = new ObjectArrayList<>();
    private Vec3 requestedStation = Vec3.ZERO;
    private Vec3 followStation = Vec3.ZERO;
    private long refreshAt;

    /** Keeps dispersed indoor stations in free space instead of repeatedly trying to path into a wall. */
    public Vec3 following(FloatingGunFlight gun, Vec3 desired, Vec3 fallback) {
        long now = gun.level().getGameTime();
        if (now < refreshAt && desired.distanceToSqr(requestedStation) < .25) return followStation;
        requestedStation = desired;
        refreshAt = now + 10;
        if (FlightClearance.canOccupy(gun, desired)) return followStation = desired;
        var neighbors = stations(gun, AABB.ofSize(desired, 12, 8, 12));
        Vec3 selected = fallback;
        double best = Double.POSITIVE_INFINITY;
        for (int height = -2; height <= 1; height++) for (int ring = 0; ring <= 2; ring++) {
            for (int direction = 0; direction < (ring == 0 ? 1 : 8); direction++) {
                if (ring == 0 && height == 0) continue;
                double angle = direction * Math.PI / 4;
                Vec3 candidate = desired.add(Math.cos(angle) * ring * 1.5, height, Math.sin(angle) * ring * 1.5);
                if (!FlightClearance.canOccupy(gun, candidate)) continue;
                double score = candidate.distanceToSqr(desired) + penalty(candidate, neighbors);
                if (score < best) {
                    best = score;
                    selected = candidate;
                }
            }
        }
        return followStation = selected;
    }

    public Vec3 steer(FloatingGunFlight gun, Vec3 preferred) {
        gun.level().getEntities(DRONES, gun.getBoundingBox().inflate(5), other -> other != gun, nearby);
        Vec3 center = gun.getBoundingBox().getCenter();
        Vec3 separation = Vec3.ZERO;
        for (int index = 0; index < nearby.size(); index++) {
            FloatingGunFlight other = nearby.get(index);
            Vec3 gap = center.subtract(other.getBoundingBox().getCenter());
            double distance = gap.length();
            int side = gun.getId() < other.getId() ? -1 : 1;
            if (distance < CLEARANCE) {
                Vec3 away = distance < 1.0e-4 ? new Vec3(side, 0, 0) : gap.scale(1 / distance);
                separation = separation.add(away.scale((CLEARANCE - distance) / CLEARANCE * .22));
            }
            Vec3 relative = preferred.subtract(other.getDeltaMovement());
            double closing = -gap.dot(relative);
            if (closing > 0 && gap.add(relative.scale(Math.min(4, closing / relative.lengthSqr()))).lengthSqr() < CLEARANCE * CLEARANCE) {
                Vec3 sidestep = new Vec3(-preferred.z, 0, preferred.x);
                if (sidestep.lengthSqr() < 1.0e-8) sidestep = new Vec3(side, 0, 0);
                else sidestep = sidestep.normalize();
                separation = separation.add(sidestep.scale(.14));
            }
        }
        nearby.clear();
        if (separation == Vec3.ZERO) return preferred;
        Vec3 motion = preferred.add(separation);
        if (motion.lengthSqr() > .55 * .55) motion = motion.normalize().scale(.55);
        return FlightClearance.clear(gun, center, center.add(motion.scale(2))) ? motion : preferred;
    }

    /** Snapshot each center once for the whole batch of prospective stations. */
    public static ObjectList<Vec3> stations(FloatingGunFlight gun, AABB area) {
        var nearby = new ObjectArrayList<FloatingGunFlight>();
        gun.level().getEntities(DRONES, area, other -> other != gun, nearby);
        if (nearby.isEmpty()) return ObjectList.of();
        var positions = new ObjectArrayList<Vec3>(nearby.size());
        for (var other : nearby) positions.add(other.getBoundingBox().getCenter());
        return positions;
    }

    public static double penalty(Vec3 station, ObjectList<Vec3> neighbors) {
        double penalty = 0;
        for (int index = 0; index < neighbors.size(); index++) {
            double squared = station.distanceToSqr(neighbors.get(index));
            if (squared >= (CLEARANCE + 1) * (CLEARANCE + 1)) continue;
            double gap = CLEARANCE + 1 - Math.sqrt(squared);
            penalty += gap * gap * 20;
        }
        return penalty;
    }
}
