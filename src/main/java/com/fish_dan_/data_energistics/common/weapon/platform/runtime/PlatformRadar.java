package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.effect.RadixRedundancyEffectLogic;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunTargeting;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay.Detection;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarSweep;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.TargetSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.Comparator;

/** A bounded sweep publishes only confirmed lines of sight. Losing sight retracts any pending update. */
final class PlatformRadar {

    private static final int RADIUS = 64 * 16;
    private static final int REPORTS_PER_TICK = 8;
    private static final int CONTACTS_PER_TICK = 192;
    private static final int BLOCKS_PER_SWEEP = 8 * RADIUS;
    private final IntOpenHashSet present = new IntOpenHashSet();
    private final ObjectArrayList<LivingEntity> candidates = new ObjectArrayList<>();
    private final Reference2ObjectLinkedOpenHashMap<LivingEntity, TargetSnapshot> contacts = new Reference2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectOpenHashMap<TargetSnapshot> changed = new Int2ObjectOpenHashMap<>();
    private final IntArrayList removed = new IntArrayList();
    private final ReferenceOpenHashSet<LivingEntity> echoes = new ReferenceOpenHashSet<>();
    private RadarSweep previous = RadarSweep.EMPTY;
    private int cursor;
    private State state = State.DISABLED;

    void tick(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        if (!runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true) ||
                !runtime.platform.getOrDefault(DEDataComponents.PLATFORM_HUD_SETTINGS, PlatformHudDisplay.DEFAULT)
                        .tracksTargets(runtime.inventory.upgrades().unlocks)) {
            if (state != State.DISABLED) {
                PlatformRpc.radar(player, RadarDelta.CLEAR);
                contacts.clear();
                echoes.clear();
                previous = RadarSweep.EMPTY;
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

        updateReports(runtime, targeting);
        sweep(runtime, targeting);
        if (!removed.isEmpty() || state == State.RESET || player.tickCount % 5 == 0 && !changed.isEmpty()) send(player);
        if (player.tickCount % 10 == 0 || echoes.isEmpty() && previous.sectors() != 0) {
            var returns = RadarSweep.capture(player, echoes);
            if (!returns.equals(previous)) {
                PlatformRpc.echoes(player, returns);
                previous = returns;
            }
        }
    }

    private void send(ServerPlayer player) {
        PlatformRpc.radar(player,
                new RadarDelta(state == State.RESET, new ObjectArrayList<>(changed.values()), new IntArrayList(removed)));
        state = State.TRACKING;
        changed.clear();
        removed.clear();
    }

    private void refresh(PlatformRuntime runtime, GunTargeting targeting) {
        var player = runtime.player;
        candidates.clear();
        targeting.collect(RADIUS, candidates, entity -> entity != player && entity.isAlive() && !entity.isSpectator() &&
                player.distanceToSqr(entity) <= RADIUS * RADIUS);
        candidates.sort(Comparator.<LivingEntity>comparingInt(entity -> runtime.locks.contains(entity.getUUID()) ? 0 : 1)
                .thenComparingDouble(player::distanceToSqr));
        present.clear();
        for (LivingEntity entity : candidates) present.add(entity.getId());
        echoes.removeIf(entity -> !present.contains(entity.getId()));
        var iterator = contacts.keySet().iterator();
        while (iterator.hasNext()) {
            int id = iterator.next().getId();
            if (!present.contains(id)) {
                iterator.remove();
                retract(id);
            }
        }
        if (cursor >= candidates.size()) cursor = 0;
    }

    /** Revisit known contacts in publication order. Metadata work stays bounded even in a crowded room. */
    private void updateReports(PlatformRuntime runtime, GunTargeting targeting) {
        for (int count = Math.min(REPORTS_PER_TICK, contacts.size()); count > 0; count--) {
            observe(runtime, targeting, contacts.firstKey(), true);
        }
    }

    /** Reserve the foreground checks, then share the remaining sweep budget across all cameras. */
    private void sweep(PlatformRuntime runtime, GunTargeting targeting) {
        int priority = REPORTS_PER_TICK;
        for (var id : runtime.locks) {
            if (runtime.level.getEntity(id) instanceof LivingEntity entity) observe(runtime, targeting, entity, false);
            if (--priority == 0) break;
        }
        int limit = runtime.sight.getVisitedBlocks() + BLOCKS_PER_SWEEP;
        for (int count = Math.min(CONTACTS_PER_TICK, candidates.size()); count > 0 &&
                runtime.sight.getVisitedBlocks() < limit; count--) {
            LivingEntity entity = candidates.get(cursor++);
            if (cursor == candidates.size()) cursor = 0;
            observe(runtime, targeting, entity, false);
        }
    }

    private void observe(PlatformRuntime runtime, GunTargeting targeting, LivingEntity entity, boolean refresh) {
        var detection = runtime.player.distanceToSqr(entity) > RADIUS * RADIUS ? Detection.NONE : runtime.sight.detect(entity);
        if (detection == Detection.RADAR) echoes.add(entity);
        else if (!echoes.isEmpty()) echoes.remove(entity);
        if (!detection.confirmed()) {
            if (contacts.remove(entity) != null) retract(entity.getId());
        } else if (refresh || !contacts.containsKey(entity)) {
            report(runtime, targeting, entity);
        }
    }

    private void report(PlatformRuntime runtime, GunTargeting targeting, LivingEntity entity) {
        var player = runtime.player;
        int id = entity.getId();
        var bounds = entity.getBoundingBox();
        boolean friendly = entity instanceof Player ally ? targeting.allied(ally) : player.isAlliedTo(entity);
        int color = friendly ? 0x75e8a6 :
                entity instanceof Enemy || runtime.locks.contains(entity.getUUID()) ? 0xff626f : 0xffd367;
        var snapshot = new TargetSnapshot(id, entity.getHealth(), entity.getMaxHealth(),
                RadixRedundancyEffectLogic.layers(entity), color, entity.getDisplayName(),
                new Vec3(bounds.minX, bounds.minY, bounds.minZ), new Vec3(bounds.maxX, bounds.maxY, bounds.maxZ),
                entity.position().subtract(entity.xo, entity.yo, entity.zo));
        if (!snapshot.equals(contacts.putAndMoveToLast(entity, snapshot))) {
            changed.put(id, snapshot);
            if (changed.size() == RadarDelta.MAX_CHANGES) send(player);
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
