package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.function.BiPredicate;

/** Incremental six-neighbor A* over unit-cost edges. Clearance is evaluated on the server thread. */
public final class FlightPathSearch {

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int CLOSED = -1;
    private final BiPredicate<Vec3, Vec3> clear;
    private final Vec3 goal;
    private final ObjectHeapPriorityQueue<Node> open = new ObjectHeapPriorityQueue<>();
    private final Long2IntOpenHashMap costs = new Long2IntOpenHashMap();
    private int expanded;
    @Getter
    private ObjectList<Vec3> result = ObjectList.of();
    @Getter
    private boolean complete;

    public FlightPathSearch(Vec3 origin, Vec3 goal, BiPredicate<Vec3, Vec3> clear) {
        this.clear = clear;
        this.goal = goal;
        long start = BlockPos.containing(origin).asLong();
        costs.defaultReturnValue(Integer.MAX_VALUE);
        costs.put(start, 0);
        open.enqueue(new Node(start, origin, 0, origin.distanceTo(goal), null));
    }

    /** Returns the number of queue entries consumed. Completed and cancelled searches spend no budget. */
    public int advance(int budget) {
        if (complete) return 0;
        int used = 0;
        while (used < budget && !open.isEmpty()) {
            used++;
            Node node = open.dequeue();
            // A closed cost beats every non-negative route and also identifies stale queue entries.
            if (costs.put(node.position(), CLOSED) == CLOSED) continue;
            Vec3 from = node.point();
            if (from.distanceToSqr(goal) < 4 && clear.test(from, goal)) {
                // A unit-cost edge contributes exactly one waypoint. Fill backwards from the final node.
                Vec3[] points = new Vec3[node.cost() + 1];
                points[node.cost()] = goal;
                for (var step = node; step.parent != null; step = step.parent) points[step.cost - 1] = step.point;
                result = ObjectList.of(points);
                complete = true;
                return used;
            }
            if (++expanded >= 16384) {
                complete = true;
                return used;
            }
            int cost = node.cost() + 1;
            for (Direction direction : DIRECTIONS) {
                long key = BlockPos.offset(node.position(), direction);
                if (cost >= costs.get(key)) continue;
                Vec3 next = center(key);
                if (!clear.test(from, next)) continue;
                costs.put(key, cost);
                open.enqueue(new Node(key, next, cost, cost + next.distanceTo(goal), node));
            }
        }
        complete = open.isEmpty();
        return used;
    }

    public void cancel() {
        complete = true;
    }

    private static Vec3 center(long position) {
        return new Vec3(BlockPos.getX(position) + .5, BlockPos.getY(position) + .5, BlockPos.getZ(position) + .5);
    }

    private record Node(long position, Vec3 point, int cost, double score, @Nullable Node parent) implements Comparable<Node> {

        @Override
        public int compareTo(Node other) {
            return Double.compare(score, other.score);
        }
    }
}
