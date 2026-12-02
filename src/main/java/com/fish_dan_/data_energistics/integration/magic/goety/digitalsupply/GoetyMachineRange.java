package com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Visits block entities inside a cube without requesting a chunk from the server. */
@NullMarked
public final class GoetyMachineRange {

    static final int SUPPLY_RADIUS = 7;

    private GoetyMachineRange() {}

    public static @Nullable BlockEntity loadedEntity(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            var entity = chunk == null ? null : chunk.getBlockEntities().get(pos);
            return entity == null || entity.isRemoved() ? null : entity;
        }
        return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
    }

    static void visit(ServerLevel level, BlockPos center, int radius, Consumer<BlockEntity> visitor) {
        anyMatch(level, center, radius, entity -> {
            visitor.accept(entity);
            return false;
        });
    }

    static boolean hasActiveSupply(ServerLevel level, BlockPos center) {
        return anyMatch(level, center, SUPPLY_RADIUS, entity -> {
            if (!(entity instanceof DigitalSupplyInterfaceTarget target)) return false;
            var node = target.gridNode();
            return node != null && node.isActive() && target.networkStorage() != null;
        });
    }

    static boolean anyMatch(ServerLevel level, BlockPos center, int radius, Predicate<BlockEntity> predicate) {
        int minX = center.getX() - radius;
        int maxX = center.getX() + radius;
        int minZ = center.getZ() - radius;
        int maxZ = center.getZ() + radius;
        for (int x = minX >> 4; x <= maxX >> 4; x++) {
            for (int z = minZ >> 4; z <= maxZ >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    var pos = entity.getBlockPos();
                    if (!entity.isRemoved() && pos.getX() >= minX && pos.getX() <= maxX &&
                            pos.getZ() >= minZ && pos.getZ() <= maxZ && Math.abs(pos.getY() - center.getY()) <= radius &&
                            predicate.test(entity))
                        return true;
                }
            }
        }
        return false;
    }
}
