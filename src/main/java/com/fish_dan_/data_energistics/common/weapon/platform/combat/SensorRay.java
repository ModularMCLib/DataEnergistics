package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.Tags;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** One observer on the server thread. A visual ray neither predicts a shot nor loads missing terrain. */
@RequiredArgsConstructor
public final class SensorRay {

    public enum Detection {

        NONE,
        RADAR,
        VISUAL,
        THERMAL;

        /** Living targets emit heat even while invisible. Radar alone supplies no identity. */
        public static Detection channel(Player owner, LivingEntity target, boolean thermal) {
            if (!target.isInvisibleTo(owner)) return VISUAL;
            return thermal ? THERMAL : RADAR;
        }

        public boolean confirmed() {
            return this == VISUAL || this == THERMAL;
        }
    }

    private final Entity observer;
    private Vec3 origin = Vec3.ZERO;
    private CollisionContext collision = CollisionContext.empty();
    private @Nullable LevelChunk chunk;
    private long sampledAt = Long.MIN_VALUE;
    private Vec3 destination = Vec3.ZERO;
    private Detection signal = Detection.NONE;

    @Getter
    private int visitedBlocks;

    public Detection sample(Vec3 center, Detection channel) {
        visitedBlocks = 0;
        if (!(observer instanceof Player) &&
                (observer.isRemoved() || observer.distanceToSqr(center) > GunTargeting.FIRE_CONTROL_RADIUS_SQUARED))
            return Detection.NONE;
        long now = observer.level().getGameTime();
        if (sampledAt != now) {
            sampledAt = now;
            chunk = null;
            origin = observer instanceof Player ? observer.getEyePosition() : observer.getBoundingBox().getCenter();
            collision = CollisionContext.of(observer);
        }
        destination = center;
        signal = channel;
        return BlockGetter.traverseBlocks(origin, center, this, SensorRay::testBlock, ray -> ray.signal);
    }

    /** A null result continues the ray. Foliage can yield a return without a positive identification. */
    private @Nullable Detection testBlock(BlockPos pos) {
        visitedBlocks++;
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        if (chunk == null || chunk.getPos().x != x || chunk.getPos().z != z) {
            chunk = observer.level().getChunkSource().getChunkNow(x, z);
            if (chunk == null) return Detection.NONE;
        }
        var state = chunk.getBlockState(pos);
        if (state.isAir()) return null;
        if (state.is(BlockTags.LEAVES) ||
                signal == Detection.THERMAL && (state.is(Tags.Blocks.GLASS_BLOCKS) || state.is(Tags.Blocks.GLASS_PANES))) {
            signal = Detection.RADAR;
            return null;
        }
        var shape = ClipContext.Block.VISUAL.get(state, observer.level(), pos, collision);
        return shape.clip(origin, destination, pos) == null ? null : Detection.NONE;
    }
}
