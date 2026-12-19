package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay.Detection;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.ScoutSearch;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.world.entity.LivingEntity;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** One outstanding search per platform. Only the server correlates the anonymous return with its source. */
@NullMarked
@RequiredArgsConstructor
final class ScoutDispatch {

    private final MountedGuns mounted;
    private final int[] masks = new int[WeaponPlatformInventory.CHIP_SLOT];
    private final Int2LongOpenHashMap retryAt = new Int2LongOpenHashMap();
    private @Nullable Order order;

    private record Order(int slot, LivingEntity echo, ScoutSearch search) {}

    /** Recheck the return after registering cameras. Only confirmation wakes idle selectors. */
    boolean confirm(GunSlot.Tick tick, TargetSight sight, boolean enabled) {
        if (order == null) return false;
        var echo = order.echo;
        var detection = enabled && tick.scan().inRange(echo) ? sight.detect(echo) : Detection.NONE;
        if (detection == Detection.RADAR && tick.scan().priority(echo, settings(order.slot), false) >= 0) {
            order.search.update(echo.position());
            return false;
        }
        order = null;
        return detection.confirmed();
    }

    @Nullable
    ScoutSearch orderFor(int slot) {
        return order != null && order.slot == slot ? order.search : null;
    }

    /** Use actual idle positions after combat, rally and network orders. Never displace a scout in flight. */
    void assign(GunSlot.Tick tick, ObjectList<GunSlot.Status> guns, ObjectList<LivingEntity> echoes) {
        if (order != null) {
            for (var gun : guns) if (gun.state() == GunState.SCOUTING) return;
            if (order.search.isExhausted()) retryAt.put(order.echo.getId(), tick.now() + 100);
            order = null;
        }
        if (echoes.isEmpty()) return;
        int requested = 0;
        for (var gun : guns) {
            int mask = gun.state() == GunState.PATROLLING ? tick.scan().targetMask(settings(gun.slot())) : 0;
            masks[gun.slot()] = mask;
            requested |= mask;
        }
        if (requested == 0) return;
        if (!retryAt.isEmpty()) retryAt.values().removeIf((long until) -> tick.now() >= until);

        double closest = Double.POSITIVE_INFINITY;
        LivingEntity selected = null;
        int slot = -1;
        for (var echo : echoes) {
            if (!tick.scan().inRange(echo) || retryAt.containsKey(echo.getId())) continue;
            var type = GunTargetType.of(echo);
            if (!type.selected(requested) || !tick.scan().getTargeting().canAttack(echo)) continue;
            for (var gun : guns) {
                if (!type.selected(masks[gun.slot()])) continue;
                double distance = gun.origin().distanceToSqr(echo.position());
                if (distance >= closest) continue;
                closest = distance;
                selected = echo;
                slot = gun.slot();
            }
        }
        if (selected != null) order = new Order(slot, selected, new ScoutSearch(selected.position(), tick.now()));
    }

    private GunConfiguration settings(int slot) {
        return mounted.get(slot).getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT);
    }
}
