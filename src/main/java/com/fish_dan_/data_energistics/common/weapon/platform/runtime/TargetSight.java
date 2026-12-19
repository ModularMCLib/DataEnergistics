package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay.Detection;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** Shared optical contacts for fire control and HUD. Only the wearer contributes anonymous radar returns. */
@NullMarked
public final class TargetSight {

    private static final int SCOUT_RANGE = 48;
    private final ServerPlayer player;
    private final SensorRay wearer;
    private final ObjectArrayList<SensorRay> scouts = new ObjectArrayList<>();
    private final Reference2ObjectOpenHashMap<LivingEntity, Detection> results = new Reference2ObjectOpenHashMap<>();
    private final Function<LivingEntity, Detection> trace = this::trace;
    private long sampledAt = Long.MIN_VALUE;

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
        if (sampledAt != player.level().getGameTime()) begin();
        return results.computeIfAbsent(entity, trace);
    }

    void clear() {
        sampledAt = player.level().getGameTime();
        results.clear();
    }

    private Detection trace(LivingEntity entity) {
        if (!entity.isAlive() || entity.level() != player.level() || entity.isSpectator()) return Detection.NONE;
        var center = entity.getBoundingBox().getCenter();
        Detection direct = wearer.sample(center);
        if (entity.isInvisibleTo(player)) return direct == Detection.NONE ? Detection.NONE : Detection.RADAR;
        if (direct == Detection.VISUAL) return direct;
        for (int i = 0; i < scouts.size(); i++) {
            if (scouts.get(i).sees(center, SCOUT_RANGE)) return Detection.VISUAL;
        }
        return direct;
    }
}
