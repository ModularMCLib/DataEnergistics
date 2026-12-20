package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalQuantumAccess;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunShot;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTarget;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargetScan;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargetSelector;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.GunNavigation;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.ScoutSearch;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunState;
import com.fish_dan_.data_energistics.common.weapon.platform.network.NetworkShotPayment;
import com.fish_dan_.data_energistics.common.weapon.platform.network.NetworkShotPayment.Result;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunThermalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Server-thread lifetime of one platform slot. Only the flight and retry deadline belong to the slot. */
@NullMarked
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class GunSlot {

    private final int slot;
    private final ItemStack platform;
    private final MountedGuns mounted;
    private @Nullable Deployment deployment;
    private long retryAt;

    public record Tick(GunTargetScan scan, int capacity, boolean attackEnabled, boolean connected, double cooling, long now) {}

    public record Status(int slot, GunThermalState thermal, GunAmmunition actual, int target, GunState state,
                         int flight, Vec3 origin, Vec3 destination) {}

    /** Snapshot the existing cameras before selection, so a later slot can spot for an earlier one. */
    void relayTo(TargetSight sight, Tick tick) {
        if (deployment == null || slot >= tick.capacity) return;
        var flight = deployment.navigation.flight;
        if (flight.isRemoved() ||
                flight.distanceToSqr(tick.scan.getTargeting().owner()) > GunTargeting.FIRE_CONTROL_RADIUS_SQUARED)
            return;
        var gun = mounted.get(slot);
        if (gun.isEmpty() || GunForm.of(gun) == GunForm.MEDICAL) return;
        if (gun.getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT).enabled())
            sight.relay(deployment.selector.camera);
    }

    /** An empty or newly locked slot releases its entity and contributes no telemetry. */
    @Nullable
    Status tick(Tick tick, @Nullable ScoutSearch order) {
        ItemStack gun = slot < tick.capacity ? mounted.get(slot) : ItemStack.EMPTY;
        if (gun.isEmpty()) {
            close();
            return null;
        }
        GunForm form = GunForm.of(gun);
        GunConfiguration settings = gun.getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT);
        boolean medical = form == GunForm.MEDICAL;
        boolean enabled = settings.enabled() && (medical || tick.attackEnabled);
        GunAmmunition actual = medical ? GunAmmunition.BINARY : settings.ammunition();
        var stored = gun.getOrDefault(DEDataComponents.GUN_THERMAL, GunThermalState.COLD);
        var thermal = stored.cooled(tick.now, tick.cooling);
        var targeting = tick.scan.getTargeting();
        var player = targeting.owner();
        var active = deploy(player, form, tick.now);
        if (active == null) {
            Vec3 origin = player.getEyePosition();
            return new Status(slot, thermal, actual, -1, GunState.ERROR, -1, origin, origin);
        }

        var navigation = active.navigation;
        var flight = navigation.flight;
        var rally = gun.get(DEDataComponents.GUN_RALLY_POINT);
        var target = active.select(tick, form, settings, enabled);
        GunState state = null;
        if (!enabled) state = GunState.DISABLED;
        else if (thermal.overheated()) state = GunState.OVERHEATED;
        else if (!tick.connected) state = GunState.NETWORK;
        if (state != null) {
            // The HUD can keep tracking a target while the drone follows its owner or rally point.
            navigation.standby(form, rally);
        } else {
            if (target == null && active.selector.guarding()) navigation.standby(form, rally);
            else if (order != null && target == null && rally == null && !medical) navigation.investigate(form, order);
            else target = navigation.command(form, target, rally);
            if (tick.now < retryAt) state = GunState.ERROR;
            else if (navigation.scouting()) state = GunState.SCOUTING;
            else if (target == null) state = navigation.patrolling() ? GunState.PATROLLING : GunState.SEARCHING;
            else if (!target.clear()) state = GunState.APPROACHING;
            else if (thermal.readyAt() > tick.now) state = GunState.COOLDOWN;
            else {
                var paid = fire(targeting, target, actual, medical);
                if (paid == null) state = GunState.RESOURCES;
                else if (!paid.accepted()) {
                    retryAt = tick.now + form.interval;
                    state = GunState.ERROR;
                } else {
                    actual = paid.ammunition();
                    thermal = thermal.fired(tick.now, form);
                    state = thermal.overheated() ? GunState.OVERHEATED : GunState.FIRING;
                }
            }
        }

        boolean completed = rally != null && !navigation.rallying();
        if (completed) gun.remove(DEDataComponents.GUN_RALLY_POINT);
        boolean cooledOrFired = stored != thermal;
        if (cooledOrFired) gun.set(DEDataComponents.GUN_THERMAL, thermal);
        if (completed || cooledOrFired) mounted.changed(slot);
        if (target == null) {
            Vec3 origin = flight.getBoundingBox().getCenter();
            return new Status(slot, thermal, actual, -1, state, flight.getId(), origin, origin);
        }
        var shot = target.solution();
        return new Status(slot, thermal, actual, target.entity().getId(), state, flight.getId(), shot.origin(), shot.impact());
    }

    private @Nullable Deployment deploy(ServerPlayer player, GunForm form, long now) {
        if (deployment != null && !deployment.navigation.flight.isRemoved()) return deployment;
        if (now < retryAt) return null;
        var navigation = new GunNavigation(player, platform, slot, form);
        if (!player.serverLevel().addFreshEntity(navigation.flight)) {
            retryAt = now + 20;
            return null;
        }
        deployment = new Deployment(navigation, new GunTargetSelector(navigation.flight, navigation::canPursue));
        return deployment;
    }

    private @Nullable Result fire(GunTargeting targeting, GunTarget target, GunAmmunition selected, boolean medical) {
        // An earlier impact in the same tick can change access to the player's quantum network.
        var connection = TerminalQuantumAccess.resolve(targeting.owner());
        if (connection == null) return null;
        var shot = target.solution();
        return NetworkShotPayment.tryPay(platform, connection, shot.form().energy, selected, selected.amount, medical,
                ammunition -> GunShot.fire(targeting, target.entity(), shot, ammunition));
    }

    public void close() {
        retryAt = 0;
        if (deployment == null) return;
        deployment.navigation.flight.discard();
        deployment = null;
    }

    /** Only the player's manual locks outlive the deployed entity. */
    private record Deployment(GunNavigation navigation, GunTargetSelector selector) {

        private @Nullable GunTarget select(Tick tick, GunForm form, GunConfiguration settings, boolean enabled) {
            if (!enabled) {
                selector.clear();
                return null;
            }
            if (navigation.flight.form() != form) selector.clear();
            return selector.select(tick.scan, form, settings, tick.now);
        }
    }
}
