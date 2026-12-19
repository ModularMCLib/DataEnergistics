package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunFormation;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTarget;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.EquippedWeaponPlatform;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Server-thread orders and steering for one deployment, bound to its original wearer and equipment. */
public final class GunNavigation {

    public final FloatingGunFlight flight;
    private final ServerPlayer player;
    private final ItemStack platform;
    private final int slot;
    private final FlightRoute route;
    private final GunFlightEngagement engagement = new GunFlightEngagement();
    private final GunFlightSpacing spacing = new GunFlightSpacing();
    private final GunPatrol patrol;
    private @Nullable ScoutSearch search;
    private Vec3 destination;
    private Vec3 facing;
    private Vec3 previousOwnerPosition;
    private boolean returning;
    private @Nullable GunRallyPoint rallyCommand;
    private boolean rallyComplete;
    private long commandedAt;

    public GunNavigation(ServerPlayer player, ItemStack platform, int slot, GunForm form) {
        this.player = player;
        this.platform = platform;
        this.slot = slot;
        patrol = new GunPatrol(slot);
        flight = new FloatingGunFlight(player, form, this);
        route = new FlightRoute((from, to) -> FlightClearance.clear(flight, from, to));
        previousOwnerPosition = player.position();
        destination = following();
        flight.setPos(destination.subtract(0, flight.getBbHeight() / 2, 0));
        facing = destination.add(player.getViewVector(1).scale(10));
        commandedAt = flight.level().getGameTime();
    }

    private Vec3 following() {
        return spacing.following(flight, player.position().add(GunFormation.offset(player, slot)), player.getEyePosition());
    }

    /** A failed pursuit cools down locally without removing the player's manual lock. */
    public boolean canPursue(LivingEntity target) {
        return engagement.available(target.getUUID(), flight.level().getGameTime());
    }

    public boolean rallying() {
        return rallyCommand != null && !rallyComplete;
    }

    public boolean patrolling() {
        return patrol.active();
    }

    public boolean scouting() {
        return search != null;
    }

    public void standby(GunForm form, @Nullable GunRallyPoint rally) {
        steer(form, null, rally, false, null);
    }

    public void investigate(GunForm form, ScoutSearch order) {
        steer(form, null, null, true, order);
    }

    /** Return the shot still valid after relocation and navigation, before the slot pays for it. */
    public @Nullable GunTarget command(GunForm form, @Nullable GunTarget target, @Nullable GunRallyPoint rally) {
        return steer(form, target, rally, target == null && form != GunForm.MEDICAL, null);
    }

    private @Nullable GunTarget steer(GunForm form, @Nullable GunTarget target, @Nullable GunRallyPoint rally,
                                      boolean patrolEnabled, @Nullable ScoutSearch order) {
        flight.setForm(form);
        if (search != null && search != order) route.cancel();
        search = order;
        var level = flight.level();
        commandedAt = level.getGameTime();
        if (rallyCommand != rally) {
            rallyCommand = rally;
            rallyComplete = false;
            if (rally != null) returning = false;
            route.cancel();
        }
        // Owners can teleport while the old chunk is no longer ticking the flight.
        boolean relocated = flight.distanceToSqr(player) > 320 * 320 ||
                previousOwnerPosition.distanceToSqr(player.position()) > 96 * 96;
        previousOwnerPosition = player.position();
        if (relocated) {
            rallyComplete = true;
            returning = false;
            destination = following();
            flight.setPos(destination.subtract(0, flight.getBbHeight() / 2, 0));
            flight.setDeltaMovement(Vec3.ZERO);
            route.cancel();
            engagement.stop();
            patrol.stop();
            search = null;
            target = null;
        } else {
            Vec3 center = flight.getBoundingBox().getCenter();
            Vec3 station = null;
            if (search != null) {
                station = search.next(flight, center, commandedAt);
                if (station == null) {
                    search = null;
                    route.cancel();
                }
            }
            if (patrolEnabled && station == null && rally == null && center.distanceToSqr(player.position()) > 32 * 32)
                returning = true;
            if (returning) {
                station = following();
                if (center.distanceToSqr(station) < 4) returning = false;
            }
            if (rally != null && !rallyComplete && !returning) station = rallyStation(rally, center);
            if (target == null || returning || rallying() || target.entity() == player) {
                engagement.stop();
            } else {
                station = engagement.destination(flight, target, slot, commandedAt);
                if (station == null) target = null;
            }
            if (patrolEnabled && station == null && rally == null) {
                station = patrol.next(flight, player.position(), center, commandedAt);
            } else if (patrol.active()) {
                patrol.stop();
                route.cancel();
            }
            destination = station == null ? following() : station;
        }
        if (target != null) facing = target.solution().impact();
        else if (patrol.active() || scouting()) facing = destination;
        else facing = destination.add(player.getViewVector(1).scale(10));
        return target;
    }

    private @Nullable Vec3 rallyStation(GunRallyPoint rally, Vec3 center) {
        Vec3 anchor = rally.position();
        if (rally.dimension().equals(flight.level().dimension()) && player.position().distanceToSqr(anchor) <= 320 * 320 &&
                loaded(anchor)) {
            Vec3 station = rally.formation(slot);
            if (center.distanceToSqr(station) > 1 && loaded(station)) return station;
        }
        rallyComplete = true;
        return null;
    }

    private boolean loaded(Vec3 point) {
        return flight.level().getChunkSource().hasChunk(SectionPos.blockToSectionCoord(point.x),
                SectionPos.blockToSectionCoord(point.z));
    }

    void tick() {
        if (!player.isAlive() || player.isSpectator() || player.level() != flight.level() ||
                EquippedWeaponPlatform.find(player) != platform) {
            flight.discard();
            return;
        }
        long now = flight.level().getGameTime();
        if (now - commandedAt > 10) standby(flight.form(), rallyCommand);
        Vec3 center = flight.getBoundingBox().getCenter();
        Vec3 next = route.next(center, destination, now);
        if (next == null) {
            if (search != null) {
                search.blocked();
                route.cancel();
            } else if (patrol.active()) {
                patrol.blocked(now);
                route.cancel();
            } else if (engagement.pathFailed(now)) route.cancel();
            else {
                rallyComplete = true;
                returning = true;
            }
            next = center;
        }
        Vec3 delta = next.subtract(center);
        double speed = Math.min(0.55, delta.length() * 0.16);
        Vec3 motion = spacing.steer(flight, flight.getDeltaMovement().scale(0.6).add(delta.normalize().scale(speed * 0.4)));
        flight.setDeltaMovement(motion);
        Vec3 beforeMove = flight.position();
        flight.move(MoverType.SELF, motion);
        flight.setDeltaMovement(flight.position().subtract(beforeMove));
        flight.face(facing.subtract(flight.getBoundingBox().getCenter()));
    }

    void removed() {
        route.cancel();
    }
}
