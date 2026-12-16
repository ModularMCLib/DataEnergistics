package com.fish_dan_.data_energistics.integration.ae.ae2.crank.work;

import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Work;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;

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

    private final @Nullable Seat[] seats = new Seat[CrankRodGeometry.ARM_COUNT];
    private float angle;
    private float speed;
    private int recovering;
    private int changes;

    public CrankCrew(CrankWorkSnapshot state, int mask) {
        angle = state.angle();
        for (var member : state.workers()) {
            if ((mask & (1 << member.slot())) == 0) continue;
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

    public boolean tryAssign(ServerLevel level, WoodenCrankBlockEntity crank, int mask, DollEntity doll) {
        if (doll.level() != level || !doll.availableForCrank()) return false;
        for (Seat seat : seats) {
            if (seat != null && seat.id().equals(doll.getUUID())) return false;
        }
        var machine = crank.crankable();
        if (machine == null || !machine.canTurn()) return false;

        var geometry = new CrankRodGeometry(crank, angle);
        for (int free = mask; free != 0; free &= free - 1) {
            int slot = Integer.numberOfTrailingZeros(free);
            if (seats[slot] != null || !assign(level, crank, geometry, slot, doll)) continue;
            crank.markForUpdate();
            return true;
        }
        return false;
    }

    public void tick(ServerLevel level, WoodenCrankBlockEntity crank) {
        BlockPos pos = crank.getBlockPos();
        long clock = level.getGameTime() + pos.asLong();
        boolean scan = Math.floorMod(clock, SCAN_INTERVAL) == 0;
        if (!scan && !occupied()) return;

        var machine = crank.crankable();
        int previousChanges = changes;
        float previousSpeed = speed;
        float previousAngle = angle;

        if (recovering > 0) recovering--;
        var current = new CrankRodGeometry(crank, angle);
        updateAssignments(level, crank, current, scan);
        boolean canTurn = machine != null && machine.canTurn();
        int workers = 0;
        double slowest = DollEntity.WALK_SPEED;
        boolean waitingForWorker = false;
        for (int slot = 0; slot < seats.length; slot++) {
            Seat seat = seats[slot];
            if (seat == null) continue;
            if (!(seat instanceof Worker worker) || !worker.ready) {
                waitingForWorker = true;
                continue;
            }
            workers++;
            slowest = Math.min(slowest, worker.doll.crankWalkingSpeed());
        }

        speed = workers == 0 || waitingForWorker || !canTurn ? 0 : (float) (slowest * workers / CrankRodGeometry.ARM_COUNT / CrankRodGeometry.TURN_RADIUS);
        boolean turned = false;
        if (speed > 0) {
            float next = angle + speed;
            if (next >= Mth.TWO_PI) {
                next -= Mth.TWO_PI;
                turned = true;
            }
            var geometry = new CrankRodGeometry(crank, next);
            if (prepareSteps(level, geometry)) {
                angle = next;
            } else {
                speed = 0;
                turned = false;
            }
        }

        var geometry = new CrankRodGeometry(crank, angle);
        for (int slot = 0; slot < seats.length; slot++) {
            if (!(seats[slot] instanceof Worker worker)) continue;
            Vec3 grip = geometry.grip(slot);
            if (worker.ready) {
                if (speed > 0) worker.doll.walkAtCrank(worker.target, grip);
                worker.doll.showCrankWork(speed > 0 ? Work.CRANKING : Work.BLOCKED, workers);
            } else {
                if (!approach(level, worker, geometry, grip)) remove(slot, pos, worker);
                else if (worker.ready) {
                    worker.doll.gripCrank(pos, slot);
                    changes++;
                }
            }
        }

        boolean assignmentsChanged = previousChanges != changes;
        if (assignmentsChanged || angle != previousAngle) crank.setChanged();
        if (assignmentsChanged || speed != previousSpeed || (speed > 0 && Math.floorMod(clock, CrankMotion.SYNC_INTERVAL) == 0)) {
            crank.markForUpdate();
        }
        if (turned) WoodenCrankBlockEntity.applyTurn(machine);
    }

    private boolean prepareSteps(ServerLevel level, CrankRodGeometry geometry) {
        for (int index = 0; index < seats.length; index++) {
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

    private void updateAssignments(ServerLevel level, WoodenCrankBlockEntity crank, CrankRodGeometry geometry, boolean scan) {
        BlockPos pos = crank.getBlockPos();
        for (int slot = 0; slot < seats.length; slot++) {
            switch (seats[slot]) {
                case Worker worker -> {
                    if (!worker.doll.isWorkingAtCrank(pos) || worker.ready && worker.doll.distanceToSqr(worker.path.stand(geometry)) > DISLODGED_DISTANCE * DISLODGED_DISTANCE) {
                        remove(slot, pos, worker);
                    }
                }
                case Reserved reserved -> {
                    if ((scan || recovering == 0) && level.getEntity(reserved.id()) instanceof DollEntity doll && doll.availableForCrank() && inReach(doll, geometry.grip(slot))) {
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

    private boolean assign(ServerLevel level, WoodenCrankBlockEntity crank, CrankRodGeometry geometry, int slot, DollEntity doll) {
        var path = CrankWalkPath.prepare(level, crank, doll, slot, angle, geometry);
        if (path == null) return false;
        Vec3 target = path.stand(geometry);
        BlockPos feet = BlockPos.containing(target);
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
        return doll.distanceToSqr(target) <= ALIGN_DISTANCE * ALIGN_DISTANCE && CrankWalkPath.clearStep(level, doll, target);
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
