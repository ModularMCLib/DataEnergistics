package com.fish_dan_.data_energistics.common.item.decor;

import com.fish_dan_.data_energistics.common.block.decor.DollBlock;
import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import org.jspecify.annotations.Nullable;

public final class DollPlacement {

    private DollPlacement() {}

    public static @Nullable DollBlockEntity deactivate(ServerPlayer player, DollEntity doll) {
        var level = player.serverLevel();
        BlockPos pos = doll.blockPosition();
        if (!doll.mayEdit(player) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;

        var previous = level.getBlockState(pos);
        if (!previous.isAir()) return null;
        var state = DEBlocks.DOLL.get().defaultBlockState().setValue(DollBlock.FACING, doll.getDirection());
        var shape = state.getCollisionShape(level, pos, CollisionContext.of(doll));
        if (!level.isUnobstructed(doll, shape.move(pos.getX(), pos.getY(), pos.getZ()))) return null;

        var previousBlock = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS)) return null;
        if (EventHooks.onBlockPlace(player, previousBlock, Direction.UP)) {
            previousBlock.restore(Block.UPDATE_CLIENTS);
            return null;
        }
        var placed = level.getBlockState(pos);
        if (!placed.is(DEBlocks.DOLL.get())) return null;
        if (!(level.getBlockEntity(pos) instanceof DollBlockEntity block)) {
            previousBlock.restore(Block.UPDATE_CLIENTS);
            return null;
        }
        block.restoreFromEntity(player, doll);
        doll.discard();
        level.updateNeighborsAt(pos, state.getBlock());
        return block;
    }

    public static @Nullable DollEntity activate(ServerPlayer player, BlockPos position, Direction facing, DollContents contents) {
        var level = player.serverLevel();
        if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(position.getX()), SectionPos.blockToSectionCoord(position.getZ())) || !level.isInWorldBounds(position) || !player.mayInteract(level, position)) return null;
        DollEntity doll = DEEntities.DOLL.get().create(level);
        if (doll == null) return null;
        Vec3 center = Vec3.atBottomCenterOf(position);
        doll.moveTo(center.x, center.y, center.z, facing.toYRot(), 0);
        doll.setYBodyRot(facing.toYRot());
        doll.setYHeadRot(facing.toYRot());
        // The doll fits inside the cell occupied by its block, which is removed after the spawn succeeds.
        if (!level.isUnobstructed(doll, Shapes.create(doll.getBoundingBox()))) return null;

        doll.initialize(player.getUUID(), position, contents);
        return level.addFreshEntity(doll) ? doll : null;
    }
}
