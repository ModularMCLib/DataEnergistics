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

/** A bounded sweep publishes only confirmed lines of sight. Losing sight retracts any pending update. */
final class PlatformRadar {

    private static final int RADIUS = 64 * 16;
    private final IntOpenHashSet present = new IntOpenHashSet();

    private final ObjectArrayList<LivingEntity> candidates = new ObjectArrayList<>();
    private final Int2ObjectOpenHashMap<TargetSnapshot> cache = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<TargetSnapshot> changed = new Int2ObjectOpenHashMap<>();
    private final IntArrayList removed = new IntArrayList();
    private int cursor;
    private State state = State.DISABLED;

    void tick(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        if (!runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true) ||
                !runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_SETTINGS, PlatformHudDisplay.DEFAULT).tracksTargets(runtime.inventory.upgrades().unlocks)) {
            if (state != State.DISABLED) {
                PlatformRpc.radar(player, RadarDelta.CLEAR);
                cache.clear();
                present.clear();
                cursor = 0;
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

        updateTargets(runtime, targeting);
        if (removed.isEmpty() && (player.tickCount % 5 != 0 || state == State.TRACKING && changed.isEmpty())) return;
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
                retract(id);
            }
        }
        if (cursor >= candidates.size()) cursor = 0;
    }

    private void updateTargets(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        for (int count = Math.min(8, candidates.size()); count > 0; count--) {
            LivingEntity entity = candidates.get(cursor++);
            if (cursor == candidates.size()) cursor = 0;
            int id = entity.getId();
            if (player.distanceToSqr(entity) > RADIUS * RADIUS || !runtime.sight.visible(entity)) {
                if (cache.remove(id) != null) retract(id);
                continue;
            }

            var bounds = entity.getBoundingBox();
            boolean friendly = entity instanceof Player ally ? targeting.allied(ally) : player.isAlliedTo(entity);
            int color = friendly ? 0x75e8a6 : entity instanceof Enemy || runtime.locks.contains(entity.getUUID()) ? 0xff626f : 0xffd367;
            var snapshot = new TargetSnapshot(id, entity.getHealth(), entity.getMaxHealth(), RadixRedundancyEffectLogic.layers(entity), color, entity.getDisplayName(),
                    new Vec3(bounds.minX, bounds.minY, bounds.minZ), new Vec3(bounds.maxX, bounds.maxY, bounds.maxZ), entity.position().subtract(entity.xo, entity.yo, entity.zo));
            if (!snapshot.equals(cache.put(id, snapshot))) changed.put(id, snapshot);
        }
    }

    private void retract(int id) {
        changed.remove(id);
        removed.add(id);
    }

    private enum State {
        DISABLED,
        RESET,
        TRACKING
    }
}
