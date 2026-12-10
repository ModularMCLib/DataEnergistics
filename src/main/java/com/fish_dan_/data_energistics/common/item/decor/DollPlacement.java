package com.fish_dan_.data_energistics.common.item.decor;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

import org.jspecify.annotations.Nullable;

public final class DollPlacement {

    private DollPlacement() {}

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
