package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunFiringSolution;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTarget;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** A flight's firing-position cache, progress tracking and temporary pursuit exclusions. Server thread only. */
@NullMarked
public final class GunFlightEngagement {

    private final Object2LongOpenHashMap<UUID> deferredUntil = new Object2LongOpenHashMap<>();
    private @Nullable Pursuit pursuit;

    public boolean available(UUID id, long now) {
        return now >= deferredUntil.getLong(id);
    }

    @Nullable
    public Vec3 destination(FloatingGunFlight gun, GunTarget selected, int slot, long now) {
        LivingEntity target = selected.entity();
        GunForm requestedForm = selected.solution().form();
        Vec3 center = selected.solution().origin();
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Pursuit active = pursuit;
        if (active == null || !target.getUUID().equals(active.targetId) || requestedForm != active.form) {
            pursuit = active = new Pursuit(target.getUUID(), requestedForm, center, now);
        }
        if (center.distanceToSqr(active.progressPosition) >= .25) {
            active.progressPosition = center;
            active.progressedAt = now;
        }
        double distance = idealDistance(requestedForm);
        boolean firing = selected.clear();
        double separation = center.distanceToSqr(targetCenter);
        if (firing) {
            deferredUntil.removeLong(active.targetId);
            active.startedAt = active.progressedAt = now;
            if (separation >= distance * distance * .3 && separation <= distance * distance * 2.25) {
                active.search = null;
                active.position = center;
                active.refreshAt = now + 10;
                active.targetPosition = targetCenter;
                return center;
            }
        } else if (now - active.progressedAt >= 80 || now - active.startedAt >= 600) {
            defer(active.targetId, now);
            return null;
        }
        boolean moved = targetCenter.distanceToSqr(active.targetPosition) >= 4;
        if (!moved && active.position != null && (firing || center.distanceToSqr(active.position) > .25)) {
            if (now < active.refreshAt) return active.position;
            if (canFire(gun, selected, active.position)) {
                active.refreshAt = now + 20;
                return active.position;
            }
        }
        if (active.search == null || moved) {
            active.position = null;
            active.targetPosition = targetCenter;
            var neighbors = GunFlightSpacing.stations(gun, target.getBoundingBox().inflate(distance + 4, 10, distance + 4));
            active.search = new GunFiringPositions(center, targetCenter, distance, slot, active.rejected, neighbors);
        }
        Vec3 station = active.search.advance(point -> canFire(gun, selected, point),
                point -> FlightClearance.clear(gun, center, point));
        if (station == null && !active.search.exhausted()) return center;
        active.search = null;
        active.refreshAt = now + 20;
        active.position = station == null && firing ? center : station;
        if (active.position == null) defer(active.targetId, now);
        return active.position;
    }

    private static boolean canFire(FloatingGunFlight gun, GunTarget selected, Vec3 point) {
        if (point.distanceToSqr(selected.solution().origin()) < 1.0e-8) return selected.clear();
        return FlightClearance.canOccupy(gun, point) &&
                GunFiringSolution.aimed(selected.solution().form(), point, selected.entity()).clear(gun.level(), gun);
    }

    public boolean pathFailed(long now) {
        Pursuit active = pursuit;
        if (active == null) return false;
        if (active.position != null) active.rejected.add(active.position);
        active.position = null;
        active.refreshAt = 0;
        if (active.rejected.size() >= 3) defer(active.targetId, now);
        return true;
    }

    public void stop() {
        pursuit = null;
    }

    private void defer(UUID targetId, long now) {
        deferredUntil.object2LongEntrySet().removeIf(entry -> now >= entry.getLongValue());
        deferredUntil.put(targetId, now + 80);
        stop();
    }

    private static double idealDistance(GunForm form) {
        return switch (form) {
            case NORMAL -> 10;
            case SNIPER -> 24;
            case PLASMA -> 8;
            case GRENADE -> 12;
            case MEDICAL -> 3;
        };
    }

    private static final class Pursuit {

        private final UUID targetId;
        private final GunForm form;
        private final ObjectArrayList<Vec3> rejected = new ObjectArrayList<>();
        private Vec3 targetPosition = Vec3.ZERO;
        private @Nullable GunFiringPositions search;
        private @Nullable Vec3 position;
        private Vec3 progressPosition;
        private long refreshAt;
        private long progressedAt;
        private long startedAt;

        private Pursuit(UUID targetId, GunForm form, Vec3 center, long now) {
            this.targetId = targetId;
            this.form = form;
            progressPosition = center;
            startedAt = progressedAt = now;
        }
    }
}
