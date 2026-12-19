package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay.Detection;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import lombok.AccessLevel;
import lombok.Getter;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** Shared optical contacts for fire control and HUD. Only the wearer contributes anonymous radar returns. */
@NullMarked
public final class TargetSight {

    private final ServerPlayer player;
    private final SensorRay wearer;
    private final ObjectArrayList<SensorRay> scouts = new ObjectArrayList<>();
    private final Reference2ObjectOpenHashMap<LivingEntity, Detection> results = new Reference2ObjectOpenHashMap<>();
    private final Function<LivingEntity, Detection> trace = this::trace;
    private long sampledAt = Long.MIN_VALUE;
    @Getter(AccessLevel.PACKAGE)
    private int visitedBlocks;

    public TargetSight(ServerPlayer player) {
        this.player = player;
        wearer = new SensorRay(player);
    }

    void begin() {
        scouts.clear();
        clear();
    }

    void relay(SensorRay observer) {
        scouts.add(observer);
    }

    public boolean visible(int target) {
        return player.serverLevel().getEntity(target) instanceof LivingEntity entity && visible(entity);
    }

    boolean visible(LivingEntity entity) {
        return detect(entity) == Detection.VISUAL;
    }

    Detection detect(LivingEntity entity) {
        if (sampledAt != player.level().getGameTime()) clear();
        return results.computeIfAbsent(entity, trace);
    }

    void clear() {
        sampledAt = player.level().getGameTime();
        visitedBlocks = 0;
        results.clear();
    }

    private Detection sample(SensorRay camera, Vec3 center) {
        var detection = camera.sample(center);
        visitedBlocks += camera.getVisitedBlocks();
        return detection;
    }

    private Detection trace(LivingEntity entity) {
        if (!entity.isAlive() || entity.level() != player.level() || entity.isSpectator()) return Detection.NONE;
        var center = entity.getBoundingBox().getCenter();
        Detection direct = sample(wearer, center);
        if (entity.isInvisibleTo(player)) return direct == Detection.NONE ? Detection.NONE : Detection.RADAR;
        if (direct == Detection.VISUAL) return direct;
        for (int i = 0; i < scouts.size(); i++) {
            var scout = scouts.get(i);
            if (sample(scout, center) != Detection.VISUAL) continue;
            // Nearby targets often share cover. Try the last successful observer first for the next contact.
            if (i != 0) {
                scouts.set(i, scouts.get(0));
                scouts.set(0, scout);
            }
            return Detection.VISUAL;
        }
        return direct;
    }
}
