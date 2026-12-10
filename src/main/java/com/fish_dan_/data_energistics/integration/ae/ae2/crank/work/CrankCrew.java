package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Work;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;

import appeng.block.misc.CrankBlock;
import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Server-thread ownership of the work positions on a single crank. */
public final class CrankCrew {

    private static final int SCAN_INTERVAL = 5;
    private static final int RECONNECT_TICKS = 100;
    private static final int APPROACH_TICKS = 160;
    private static final double REACH = 1.5;
    private static final double ALIGN_DISTANCE = 1.0;
    private static final double DISLODGED_DISTANCE = 0.55;
    private static final double POSITION_EPSILON = 1e-6;

    private final @Nullable Seat[] seats = new Seat[CrankRodAccess.MAX_RODS];
    private float angle;
    private float speed;
    private int recovering;
    private int changes;

    public CrankCrew(CrankWorkSnapshot state, int rods) {
        angle = state.angle();
        for (var member : state.workers()) {
            if (member.slot() >= rods) continue;
            seats[member.slot()] = new Reserved(member.doll());
            recovering = RECONNECT_TICKS;
        }
    }

    public CrankWorkSnapshot snapshot() {
        var occupied = new ObjectArrayList<CrankWorkSnapshot.Worker>();
        for (int index = 0; index < seats.length; index++) {
            Seat seat = seats[index];
            if (seat instanceof Reserved || seat instanceof Worker worker && worker.ready) {
                occupied.add(new CrankWorkSnapshot.Worker(index, seat.id()));
            }
        }
        return new CrankWorkSnapshot(angle, new ObjectImmutableList<>(occupied));
    }

    public CrankMotion motion() {
        return new CrankMotion(angle, speed);
    }

    public float angle() {
        return angle;
    }

    public boolean occupied() {
        for (Seat seat : seats) {
            if (seat != null) return true;
        }
        return false;
    }

    public void release(BlockPos pos) {
        for (Seat seat : seats) {
            if (seat instanceof Worker worker) worker.doll.leaveCrank(pos);
        }
    }

    public boolean tryAssign(ServerLevel level, CrankBlockEntity crank, int rods, DollEntity doll) {
        if (doll.level() != level || !doll.availableForCrank()) return false;
        for (Seat seat : seats) {
            if (seat != null && seat.id().equals(doll.getUUID())) return false;
        }
        var state = crank.getBlockState();
        var machine = ((CrankBlock) state.getBlock()).getCrankable(state, level, crank.getBlockPos());
        if (machine == null || !machine.canTurn()) return false;

        var geometry = new CrankRodGeometry(crank, angle);
        for (int slot = 0; slot < rods; slot++) {
            if (seats[slot] != null || !assign(level, crank, geometry, slot, doll)) continue;
            crank.markForUpdate();
            return true;
        }
        return false;
    }

    public void tick(ServerLevel level, CrankBlockEntity crank, int rods) {
        BlockPos pos = crank.getBlockPos();
        long clock = level.getGameTime() + pos.asLong();
        boolean scan = Math.floorMod(clock, SCAN_INTERVAL) == 0;
        if (!scan && !occupied()) return;

        var state = crank.getBlockState();
        var machine = ((CrankBlock) state.getBlock()).getCrankable(state, level, pos);
        int previousChanges = changes;
        float previousSpeed = speed;
        float previousAngle = angle;

        if (recovering > 0) recovering--;
        var current = new CrankRodGeometry(crank, angle);
        updateAssignments(level, crank, rods, current, scan);
        boolean canTurn = machine != null && machine.canTurn();
        int workers = 0;
        double slowest = DollEntity.WALK_SPEED;
        double outerRadius = 0;
        boolean waitingForWorker = false;
        for (int slot = 0; slot < rods; slot++) {
            Seat seat = seats[slot];
            if (seat == null) continue;
            if (!(seat instanceof Worker worker) || !worker.ready) {
                waitingForWorker = true;
                continue;
            }
            workers++;
            slowest = Math.min(slowest, worker.doll.crankWalkingSpeed());
            outerRadius = Math.max(outerRadius, CrankRodGeometry.pathRadius(slot + 1));
        }

        speed = workers == 0 || waitingForWorker || !canTurn ? 0 : (float) (slowest * workers / CrankRodAccess.MAX_RODS / outerRadius);
        boolean turned = false;
        if (speed > 0) {
            float next = angle + speed;
            if (next >= Mth.TWO_PI) {
                next -= Mth.TWO_PI;
                turned = true;
            }
            var geometry = new CrankRodGeometry(crank, next);
            if (prepareSteps(level, rods, geometry)) {
                angle = next;
            } else {
                speed = 0;
                turned = false;
            }
        }

        var geometry = new CrankRodGeometry(crank, angle);
        for (int slot = 0; slot < rods; slot++) {
            if (!(seats[slot] instanceof Worker worker)) continue;
            Vec3 grip = geometry.grip(slot + 1);
            if (worker.ready) {
                if (speed > 0) worker.doll.walkAtCrank(worker.target, grip);
                worker.doll.showCrankWork(speed > 0 ? Work.CRANKING : Work.BLOCKED, workers);
            } else {
                if (!approach(level, worker, geometry, grip)) remove(slot, pos, worker);
                else if (worker.ready) changes++;
            }
        }

        boolean assignmentsChanged = previousChanges != changes;
        if (assignmentsChanged || angle != previousAngle) crank.setChanged();
        if (assignmentsChanged || speed != previousSpeed || (speed > 0 && Math.floorMod(clock, CrankMotion.SYNC_INTERVAL) == 0)) {
            crank.markForUpdate();
        }
        if (turned) machine.applyTurn();
    }

    private boolean prepareSteps(ServerLevel level, int rods, CrankRodGeometry geometry) {
        for (int index = 0; index < rods; index++) {
            if (!(seats[index] instanceof Worker worker) || !worker.ready) continue;
            Vec3 target = worker.path.stand(geometry);
            if (!CrankWalkPath.clearStep(level, worker.doll, target)) return false;
            worker.target = target;
        }
        return true;
    }

    private static boolean approach(ServerLevel level, Worker worker, CrankRodGeometry geometry, Vec3 grip) {
        DollEntity doll = worker.doll;
        Vec3 target = worker.path.stand(geometry);
        if (++worker.approachTicks >= APPROACH_TICKS) return false;
        if (doll.navigatingToCrank()) {
            if (!canAlign(level, doll, target)) return !doll.getNavigation().isDone();
            doll.finishCrankApproach();
        }
        Vec3 delta = target.subtract(doll.position());
        double length = delta.length();
        double speed = doll.crankWalkingSpeed();
        Vec3 step = length <= speed ? target : doll.position().add(delta.scale(speed / length));
        if (CrankWalkPath.clearStep(level, doll, step)) {
            doll.walkAtCrank(step, grip);
            if (doll.distanceToSqr(target) <= POSITION_EPSILON) {
                worker.ready = true;
            }
        }
        return true;
    }

    private void updateAssignments(ServerLevel level, CrankBlockEntity crank, int rods, CrankRodGeometry geometry, boolean scan) {
        BlockPos pos = crank.getBlockPos();
        for (int slot = 0; slot < rods; slot++) {
            switch (seats[slot]) {
                case Worker worker -> {
                    if (!worker.doll.isWorkingAtCrank(pos) || worker.ready && worker.doll.distanceToSqr(worker.path.stand(geometry)) > DISLODGED_DISTANCE * DISLODGED_DISTANCE) {
                        remove(slot, pos, worker);
                    }
                }
                case Reserved reserved -> {
                    if ((scan || recovering == 0) && level.getEntity(reserved.id()) instanceof DollEntity doll
                            && doll.availableForCrank() && inReach(doll, geometry.grip(slot + 1))) {
                        if (assign(level, crank, geometry, slot, doll)) continue;
                    }
                    if (recovering == 0) {
                        seats[slot] = null;
                        changes++;
                    }
                }
                case null -> {}
            }
        }
    }

    private boolean assign(ServerLevel level, CrankBlockEntity crank, CrankRodGeometry geometry, int slot, DollEntity doll) {
        var path = CrankWalkPath.prepare(level, crank, doll, slot + 1, angle, geometry);
        if (path == null) return false;
        Vec3 target = path.stand(geometry);
        BlockPos feet = BlockPos.containing(target);
        if (!doll.isWithinRestriction(feet)) return false;
        Path approach = null;
        if (!canAlign(level, doll, target)) {
            approach = doll.getNavigation().createPath(feet, 0);
            if (approach == null || !approach.canReach() || !feet.equals(approach.getTarget())) return false;
            for (int index = 0; index < approach.getNodeCount(); index++) {
                if (!doll.isWithinRestriction(approach.getNodePos(index))) return false;
            }
        }
        if (!doll.joinCrank(crank.getBlockPos(), approach)) return false;
        seats[slot] = new Worker(doll, path);
        changes++;
        return true;
    }

    private static boolean canAlign(ServerLevel level, DollEntity doll, Vec3 target) {
        return doll.distanceToSqr(target) <= ALIGN_DISTANCE * ALIGN_DISTANCE
                && CrankWalkPath.clearStep(level, doll, target);
    }

    private static boolean inReach(DollEntity doll, Vec3 grip) {
        return grip.distanceToSqr(doll.position().add(0, doll.getBbHeight() * 0.65, 0)) <= REACH * REACH;
    }

    private void remove(int slot, BlockPos pos, Worker worker) {
        worker.doll.leaveCrank(pos);
        worker.doll.deferCrankSearch();
        seats[slot] = null;
        changes++;
    }

    private sealed interface Seat permits Reserved, Worker {

        /** Stable identity of the current or reserved occupant while this crank is loaded. */
        UUID id();
    }

    private record Reserved(UUID id) implements Seat {}

    private static final class Worker implements Seat {

        private final DollEntity doll;
        private final CrankWalkPath path;
        private Vec3 target;
        private int approachTicks;
        private boolean ready;

        private Worker(DollEntity doll, CrankWalkPath path) {
            this.doll = doll;
            this.path = path;
            target = doll.position();
        }

        @Override
        public UUID id() {
            return doll.getUUID();
        }
    }
}
