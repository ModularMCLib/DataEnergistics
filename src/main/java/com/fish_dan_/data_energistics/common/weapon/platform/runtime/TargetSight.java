package com.fish_dan_.data_energistics.common.weapon.platform.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Predicate;

/** The wearer's sight line is shared by radar and weapon guides for one server tick. Drones aim independently. */
@NullMarked
@RequiredArgsConstructor
public final class TargetSight {

    private final ServerPlayer player;
    private final Reference2BooleanOpenHashMap<LivingEntity> results = new Reference2BooleanOpenHashMap<>();
    private final Predicate<LivingEntity> trace = this::trace;
    private final BiFunction<Vec3, BlockPos, @Nullable Boolean> test = this::testBlock;
    private Vec3 eye = Vec3.ZERO;
    private CollisionContext collision = CollisionContext.empty();
    private @Nullable LevelChunk chunk;
    private long sampledAt = Long.MIN_VALUE;

    public boolean visible(int target) {
        return player.serverLevel().getEntity(target) instanceof LivingEntity entity && visible(entity);
    }

    boolean visible(LivingEntity entity) {
        long now = player.level().getGameTime();
        if (sampledAt != now) {
            sampledAt = now;
            clear();
            eye = player.getEyePosition();
            collision = CollisionContext.of(player);
        }
        return results.computeIfAbsent(entity, trace);
    }

    void clear() {
        results.clear();
        chunk = null;
    }

    private boolean trace(LivingEntity entity) {
        if (!entity.isAlive() || entity.level() != player.level() || entity.isSpectator()) return false;
        var center = entity.getBoundingBox().getCenter();
        return BlockGetter.traverseBlocks(eye, center, center, test, end -> true);
    }

    /** A null result continues the ray. Only a chunk transition needs a lookup, and missing chunks block sight. */
    private @Nullable Boolean testBlock(Vec3 end, BlockPos pos) {
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        if (chunk == null || chunk.getPos().x != x || chunk.getPos().z != z) {
            chunk = player.serverLevel().getChunkSource().getChunkNow(x, z);
            if (chunk == null) return false;
        }
        var state = chunk.getBlockState(pos);
        if (state.isAir()) return null;
        var shape = ClipContext.Block.COLLIDER.get(state, player.level(), pos, collision);
        return shape.clip(eye, end, pos) == null ? null : Boolean.FALSE;
    }
}
