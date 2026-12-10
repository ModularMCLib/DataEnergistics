package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;

import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Comparator;

/** Finds a reachable work station in distance order without loading new chunks. */
public final class NearbyCrankSearch {

    private NearbyCrankSearch() {}

    public static boolean assignNearest(ServerLevel level, DollEntity doll) {
        int radius = DollEntity.ACTIVITY_RADIUS;
        var origin = doll.blockPosition();
        var candidates = new ObjectArrayList<CrankBlockEntity>();
        for (int x = SectionPos.blockToSectionCoord(origin.getX() - radius); x <= SectionPos.blockToSectionCoord(origin.getX() + radius); x++) {
            for (int z = SectionPos.blockToSectionCoord(origin.getZ() - radius); z <= SectionPos.blockToSectionCoord(origin.getZ() + radius); z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null || !level.shouldTickBlocksAt(chunk.getPos().toLong())) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof CrankBlockEntity crank)) continue;
                    var pos = crank.getBlockPos();
                    if (doll.isWithinRestriction(pos) && pos.distToCenterSqr(doll.position()) <= radius * radius) {
                        candidates.add(crank);
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingDouble((CrankBlockEntity crank) -> crank.getBlockPos().distToCenterSqr(doll.position()))
                .thenComparingLong(crank -> crank.getBlockPos().asLong()));
        for (var crank : candidates) {
            if (((CrankRodAccess) crank).tryAssignWorker(doll)) return true;
        }
        return false;
    }
}
