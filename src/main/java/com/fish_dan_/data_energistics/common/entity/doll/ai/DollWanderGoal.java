package com.fish_dan_.data_energistics.common.entity.doll.ai;

import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** Pauses between paths and guides a displaced doll back toward its placement position. */
public final class DollWanderGoal extends Goal {

    private final DollEntity doll;
    private @Nullable Path path;
    private int nextSearch;

    public DollWanderGoal(DollEntity doll) {
        this.doll = doll;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!doll.mayWander() || doll.tickCount < nextSearch) return false;

        boolean returning = !doll.isWithinRestriction(doll.blockPosition());
        Vec3 target = returning ? LandRandomPos.getPosTowards(doll, 7, 3, Vec3.atBottomCenterOf(doll.getHome())) : LandRandomPos.getPos(doll, 6, 2);
        nextSearch = doll.tickCount + 20 + doll.getRandom().nextInt(41);
        if (target == null) return false;

        Path candidate = doll.getNavigation().createPath(BlockPos.containing(target), 0);
        if (candidate == null || !candidate.canReach()) return false;
        if (!returning) {
            for (int index = 0; index < candidate.getNodeCount(); index++) {
                if (!doll.isWithinRestriction(candidate.getNodePos(index))) return false;
            }
        }
        path = candidate;
        return true;
    }

    @Override
    public void start() {
        doll.getNavigation().moveTo(path, 1.0);
    }

    @Override
    public boolean canContinueToUse() {
        return doll.mayWander() && !doll.getNavigation().isDone();
    }

    @Override
    public void stop() {
        // Joining a crank replaces the wander route before this goal is stopped.
        if (doll.mayWander()) doll.getNavigation().stop();
        path = null;
        nextSearch = doll.tickCount + 20 + doll.getRandom().nextInt(41);
    }
}
