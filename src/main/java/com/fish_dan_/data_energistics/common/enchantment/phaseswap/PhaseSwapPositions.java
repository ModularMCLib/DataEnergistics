package com.fish_dan_.data_energistics.common.enchantment.phaseswap;

import com.fish_dan_.data_energistics.common.weapon.platform.ability.PlatformMotion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class PhaseSwapPositions {

    private PhaseSwapPositions() {}

    public static boolean trySwap(LivingEntity first, LivingEntity second) {
        if (first == second || !first.isAlive() || second.isRemoved() || !(first.level() instanceof ServerLevel level) ||
                second.level() != level || !canMove(first) || !canMove(second))
            return false;

        Vec3 firstOrigin = first.position();
        Vec3 secondOrigin = second.position();
        if (firstOrigin.equals(secondOrigin) || !fits(level, first, second, secondOrigin) || !fits(level, second, first, firstOrigin)) return false;

        if (!move(first, secondOrigin)) {
            if (!first.position().equals(firstOrigin)) move(first, firstOrigin);
            return false;
        }
        if (move(second, firstOrigin)) return true;

        // A third-party teleport hook can still cancel a move after both destinations have been checked.
        move(first, firstOrigin);
        if (!second.position().equals(secondOrigin)) move(second, secondOrigin);
        return false;
    }

    private static boolean canMove(LivingEntity entity) {
        return !entity.isSpectator() && !entity.isPassenger() && !entity.isVehicle() && !entity.isSleeping() && !PlatformMotion.blocked(entity);
    }

    private static boolean fits(ServerLevel level, LivingEntity entity, LivingEntity partner, Vec3 destination) {
        var box = entity.getBoundingBox().move(destination.subtract(entity.position()));
        var min = BlockPos.containing(box.minX, box.minY, box.minZ);
        var max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        return !level.isOutsideBuildHeight(min) && !level.isOutsideBuildHeight(max) && level.getWorldBorder().isWithinBounds(box) && areChunksLoaded(level, min, max) && level.noBlockCollision(entity, box) && level.getEntities(entity, box, obstacle -> obstacle != partner && entity.canCollideWith(obstacle)).isEmpty();
    }

    private static boolean areChunksLoaded(ServerLevel level, BlockPos min, BlockPos max) {
        int maxX = SectionPos.blockToSectionCoord(max.getX());
        int maxZ = SectionPos.blockToSectionCoord(max.getZ());
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= maxX; x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= maxZ; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    private static boolean move(LivingEntity entity, Vec3 destination) {
        entity.teleportTo(destination.x, destination.y, destination.z);
        return entity.position().equals(destination);
    }
}
