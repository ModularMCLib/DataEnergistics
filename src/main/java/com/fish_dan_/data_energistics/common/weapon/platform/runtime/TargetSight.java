package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunRayTrace;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;

import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;

import java.util.function.Predicate;

/** The wearer's sight line is shared by radar and weapon guides for one server tick. Drones aim independently. */
@NullMarked
@RequiredArgsConstructor
public final class TargetSight {

    private final ServerPlayer player;
    private final Reference2BooleanOpenHashMap<LivingEntity> results = new Reference2BooleanOpenHashMap<>();
    private final Predicate<LivingEntity> trace = this::trace;
    private long sampledAt;

    public boolean visible(int target) {
        return player.serverLevel().getEntity(target) instanceof LivingEntity entity && visible(entity);
    }

    boolean visible(LivingEntity entity) {
        long now = player.level().getGameTime();
        if (sampledAt != now) {
            sampledAt = now;
            results.clear();
        }
        return results.computeIfAbsent(entity, trace);
    }

    private boolean trace(LivingEntity entity) {
        return entity.isAlive() && entity.level() == player.level() && !entity.isSpectator() &&
                GunRayTrace.clip(player.level(), player, player.getEyePosition(), entity.getBoundingBox().getCenter()).getType() == HitResult.Type.MISS;
    }
}
