package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import it.unimi.dsi.fastutil.doubles.DoubleArrays;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntComparator;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.NullMarked;

import java.util.Arrays;

/** Per-selector scratch space. Indices refer only to the current scan and never retain entity references. */
@NullMarked
public final class GunTargetOrder {

    public static final int TRACE_BUDGET = 24;
    private static final int GROUPS = GunTargetScan.AttackPriority.values().length;
    private static final int PER_GROUP = TRACE_BUDGET / GROUPS;

    private final IntArrayList indices = new IntArrayList();
    private final IntComparator comparator = this::compare;
    private final int[] offsets = new int[GROUPS];
    private final IntArrayList selected = new IntArrayList(TRACE_BUDGET);
    private double[] priorities = DoubleArrays.EMPTY_ARRAY;
    private double[] distances = DoubleArrays.EMPTY_ARRAY;

    public void begin(int size) {
        indices.clear();
        selected.clear();
        priorities = DoubleArrays.grow(priorities, size);
        distances = DoubleArrays.grow(distances, size);
    }

    public void add(int index, double priority, double distance) {
        indices.add(index);
        priorities[index] = priority;
        distances[index] = distance;
    }

    double priority(int index) {
        return priorities[index];
    }

    private int compare(int left, int right) {
        int priority = Double.compare(priorities[left], priorities[right]);
        if (priority != 0) return priority;
        int distance = Double.compare(distances[left], distances[right]);
        return distance != 0 ? distance : Integer.compare(left, right);
    }

    /** Keep the nearest half of each group and rotate the rest. The returned view lasts until the next scan. */
    public IntList rank(boolean medical) {
        indices.unstableSort(comparator);
        if (indices.size() <= (medical ? TRACE_BUDGET : PER_GROUP)) {
            resetRotation();
            return indices;
        }
        if (medical) {
            sample(0, 0, indices.size(), TRACE_BUDGET / 2);
            return selected;
        }
        int start = 0;
        for (int group = 0; group < GROUPS; group++) {
            int end = start;
            while (end < indices.size() && priorities[indices.getInt(end)] == group) end++;
            sample(group, start, end - start, PER_GROUP / 2);
            start = end;
        }
        return selected;
    }

    private void sample(int group, int start, int size, int head) {
        if (size <= head * 2) {
            selected.addElements(selected.size(), indices.elements(), start, size);
            offsets[group] = 0;
            return;
        }
        selected.addElements(selected.size(), indices.elements(), start, head);
        int tail = size - head;
        int offset = offsets[group];
        for (int i = 0; i < head; i++) selected.add(indices.getInt(start + head + (offset + i) % tail));
        offsets[group] = (offset + head) % tail;
    }

    public void resetRotation() {
        Arrays.fill(offsets, 0);
    }
}
