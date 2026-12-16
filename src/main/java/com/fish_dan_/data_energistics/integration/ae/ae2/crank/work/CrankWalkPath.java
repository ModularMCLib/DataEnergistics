package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/** Checks a horizontal circuit at one ground height and the swept box of each actual step. */
public record CrankWalkPath(int segment, double feetY, float offset) {

    public static @Nullable CrankWalkPath prepare(ServerLevel level, WoodenCrankBlockEntity crank, DollEntity doll,
                                                  int segment, float angle, CrankRodGeometry geometry) {
        Vec3 probe = geometry.floorProbe(segment, doll.getScale());
        if (!chunksLoaded(level, new AABB(probe, probe).inflate(1))) return null;

        Vec3 from = probe.add(0, -0.22, 0);
        Vec3 to = probe.add(0, -doll.getBbHeight() - 0.12, 0);
        var floor = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, doll));
        if (floor.getType() != HitResult.Type.BLOCK || floor.getDirection() != Direction.UP) return null;
        double height = floor.getLocation().y;
        var stance = CrankRodGeometry.stance(probe.y - height, doll.getScale());
        if (stance == null) return null;
        var path = new CrankWalkPath(segment, height, stance.offset());
        int samples = Mth.ceil(Mth.TWO_PI * CrankRodGeometry.TURN_RADIUS / 0.22);
        var localBounds = doll.getBoundingBox().move(doll.position().reverse());
        for (int sample = 0; sample < samples; sample++) {
            var point = path.stand(new CrankRodGeometry(crank, angle + sample * Mth.TWO_PI / samples));
            AABB box = localBounds.move(point);
            if (!doll.isWithinRestriction(BlockPos.containing(point)) || !chunksLoaded(level, box) || !level.getWorldBorder().isWithinBounds(box) || level.getBlockCollisions(doll, box).iterator().hasNext() || !supported(level, doll, box)) return null;
        }
        return path;
    }

    public Vec3 stand(CrankRodGeometry geometry) {
        return geometry.stand(segment, feetY, offset);
    }

    public static boolean clearStep(ServerLevel level, DollEntity doll, Vec3 to) {
        Vec3 change = to.subtract(doll.position());
        AABB current = doll.getBoundingBox();
        AABB swept = current.expandTowards(change);
        return doll.isWithinRestriction(BlockPos.containing(to)) && chunksLoaded(level, swept) && level.getWorldBorder().isWithinBounds(swept) && level.noCollision(doll, swept) && supported(level, doll, current.move(change));
    }

    private static boolean supported(ServerLevel level, DollEntity doll, AABB box) {
        var sole = new AABB(box.minX + 0.02, box.minY - 0.09, box.minZ + 0.02,
                box.maxX - 0.02, box.minY + 0.001, box.maxZ - 0.02);
        return level.getBlockCollisions(doll, sole).iterator().hasNext();
    }

    private static boolean chunksLoaded(ServerLevel level, AABB box) {
        int minX = SectionPos.blockToSectionCoord(Mth.floor(box.minX));
        int maxX = SectionPos.blockToSectionCoord(Mth.floor(box.maxX));
        int minZ = SectionPos.blockToSectionCoord(Mth.floor(box.minZ));
        int maxZ = SectionPos.blockToSectionCoord(Mth.floor(box.maxZ));
        var chunks = level.getChunkSource();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!chunks.hasChunk(x, z)) return false;
            }
        }
        return true;
    }
}
