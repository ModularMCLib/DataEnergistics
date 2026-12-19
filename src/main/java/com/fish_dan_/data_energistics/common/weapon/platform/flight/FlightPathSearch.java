package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;

import java.util.function.BiPredicate;

/** Incremental six-neighbor A* over unit-cost edges. Clearance is evaluated on the server thread. */
public final class FlightPathSearch {

    private static final Direction[] DIRECTIONS = Direction.values();
    private final BiPredicate<Vec3, Vec3> clear;
    private final Vec3 origin;
    private final Vec3 goal;
    private final ObjectHeapPriorityQueue<Node> open = new ObjectHeapPriorityQueue<>();
    private final Long2IntOpenHashMap costs = new Long2IntOpenHashMap();
    private final Long2LongOpenHashMap parents = new Long2LongOpenHashMap();
    private final LongOpenHashSet closed = new LongOpenHashSet();
    @Getter
    private ObjectList<Vec3> result = ObjectList.of();
    @Getter
    private boolean complete;

    public FlightPathSearch(Vec3 origin, Vec3 goal, BiPredicate<Vec3, Vec3> clear) {
        this.clear = clear;
        this.origin = origin;
        this.goal = goal;
        long start = BlockPos.containing(origin).asLong();
        costs.defaultReturnValue(Integer.MAX_VALUE);
        costs.put(start, 0);
        open.enqueue(new Node(start, 0, origin.distanceTo(goal)));
    }

    /** Returns the number of queue entries consumed. Completed and cancelled searches spend no budget. */
    public int advance(int budget) {
        if (complete) return 0;
        int used = 0;
        while (used < budget && !open.isEmpty()) {
            used++;
            Node node = open.dequeue();
            if (!closed.add(node.position())) continue;
            Vec3 from = node.cost() == 0 ? origin : center(node.position());
            if (from.distanceToSqr(goal) < 4 && clear.test(from, goal)) {
                // A unit-cost edge contributes exactly one waypoint. Fill backwards from the final node.
                Vec3[] points = new Vec3[node.cost() + 1];
                points[node.cost()] = goal;
                long cursor = node.position();
                for (int index = node.cost() - 1; index >= 0; index--) {
                    points[index] = center(cursor);
                    cursor = parents.get(cursor);
                }
                result = ObjectList.of(points);
                complete = true;
                return used;
            }
            if (closed.size() >= 16384) {
                complete = true;
                return used;
            }
            int cost = node.cost() + 1;
            for (Direction direction : DIRECTIONS) {
                long key = BlockPos.offset(node.position(), direction);
                if (closed.contains(key) || cost >= costs.get(key)) continue;
                Vec3 next = center(key);
                if (!clear.test(from, next)) continue;
                costs.put(key, cost);
                parents.put(key, node.position());
                open.enqueue(new Node(key, cost, cost + next.distanceTo(goal)));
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

    private record Node(long position, int cost, double score) implements Comparable<Node> {

        @Override
        public int compareTo(Node other) {
            return Double.compare(score, other.score);
        }
    }
}
