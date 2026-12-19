package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.effect.RadixRedundancyEffectLogic;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.TargetSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Comparator;

/** Loaded-entity enumeration is periodic; visibility work and delta transport have independent per-tick budgets. */
final class PlatformRadar {

    private static final int RADIUS = 64 * 16;
    private final IntOpenHashSet present = new IntOpenHashSet();

    private final ObjectArrayList<LivingEntity> candidates = new ObjectArrayList<>();
    private final Int2ObjectOpenHashMap<TargetSnapshot> cache = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<Visibility> visibility = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<TargetSnapshot> changed = new Int2ObjectOpenHashMap<>();
    private final IntArrayList removed = new IntArrayList();
    private int cursor;
    private int rayCursor;
    private State state = State.DISABLED;

    void tick(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        if (!runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true) ||
                !runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_SETTINGS, PlatformHudDisplay.DEFAULT).tracksTargets(runtime.inventory.upgrades().unlocks)) {
            if (state != State.DISABLED) {
                PlatformRpc.radar(player, RadarDelta.CLEAR);
                cache.clear();
                visibility.clear();
                candidates.clear();
                changed.clear();
                removed.clear();
                state = State.DISABLED;
            }
            return;
        }
        if (state == State.DISABLED) {
            state = State.RESET;
            refresh(runtime, targeting);
        } else if (player.tickCount % 20 == 0) refresh(runtime, targeting);

        if (!candidates.isEmpty()) {
            updateVisibility(targeting, runtime.level.getGameTime());
            updateTargets(runtime, targeting);
        }
        if (player.tickCount % 5 != 0 || state == State.TRACKING && changed.isEmpty() && removed.isEmpty()) return;
        // At most eight updates per tick over five ticks fit in a single delta.
        PlatformRpc.radar(player, new RadarDelta(state == State.RESET, new ObjectArrayList<>(changed.values()), new IntArrayList(removed)));
        state = State.TRACKING;
        changed.clear();
        removed.clear();
    }

    private void refresh(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        candidates.clear();
        targeting.collect(RADIUS, candidates, entity -> entity != player && entity.isAlive() && !entity.isSpectator() && player.distanceToSqr(entity) <= RADIUS * RADIUS);
        candidates.sort(Comparator.<LivingEntity>comparingInt(entity -> runtime.locks.contains(entity.getUUID()) ? 0 : 1).thenComparingDouble(player::distanceToSqr));
        present.clear();
        for (LivingEntity entity : candidates) present.add(entity.getId());
        var iterator = cache.keySet().iterator();
        while (iterator.hasNext()) {
            int id = iterator.nextInt();
            if (!present.contains(id)) {
                iterator.remove();
                changed.remove(id);
                removed.add(id);
            }
        }
        visibility.keySet().removeIf(id -> !present.contains(id));
        if (candidates.isEmpty()) {
            cursor = rayCursor = 0;
        } else {
            cursor %= candidates.size();
            rayCursor %= candidates.size();
        }
    }

    private void updateVisibility(GunTargeting targeting, long now) {
        var player = targeting.owner();
        int rayBudget = 4;
        Vec3 eye = player.getEyePosition();
        for (int count = Math.min(16, candidates.size()); count > 0 && rayBudget > 0; count--) {
            LivingEntity entity = candidates.get(rayCursor++);
            if (rayCursor == candidates.size()) rayCursor = 0;
            if (!entity.isAlive() || entity.level() != player.level()) continue;
            Vec3 center = entity.getBoundingBox().getCenter();
            var sight = visibility.get(entity.getId());
            if (sight == null || sight.expires <= now || eye.distanceToSqr(sight.eye) > 0.25 || center.distanceToSqr(sight.center) > 0.25) {
                visibility.put(entity.getId(), new Visibility(eye, center, now + 20, targeting.visible(eye, center)));
                rayBudget--;
            }
        }
    }

    private void updateTargets(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        for (int count = Math.min(8, candidates.size()); count > 0; count--) {
            LivingEntity entity = candidates.get(cursor++);
            if (cursor == candidates.size()) cursor = 0;
            if (!entity.isAlive() || entity.level() != runtime.level) continue;
            var bounds = entity.getBoundingBox();
            boolean friendly = entity instanceof Player ally ? targeting.allied(ally) : player.isAlliedTo(entity);
            int color = friendly ? 0x75e8a6 : entity instanceof Enemy || runtime.locks.contains(entity.getUUID()) ? 0xff626f : 0xffd367;
            var sight = visibility.get(entity.getId());
            var snapshot = new TargetSnapshot(entity.getId(), entity.getHealth(), entity.getMaxHealth(), RadixRedundancyEffectLogic.layers(entity), color, entity.getDisplayName(),
                    new Vec3(bounds.minX, bounds.minY, bounds.minZ), new Vec3(bounds.maxX, bounds.maxY, bounds.maxZ), entity.position().subtract(entity.xo, entity.yo, entity.zo), sight != null && sight.visible);
            if (!snapshot.equals(cache.put(entity.getId(), snapshot))) changed.put(entity.getId(), snapshot);
        }
    }

    private enum State {
        DISABLED,
        RESET,
        TRACKING
    }

    private record Visibility(Vec3 eye, Vec3 center, long expires, boolean visible) {}
}
