/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.FactoryPortLayout.RoutedEdge;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** CalculatorCirrus origin coloring. Higher conflict weights take precedence over color distance. */
public final class EdgeColors {

    private static final int SAME_CARD = 10_000;
    private static final int SAME_GUTTER = 1_000;
    private static final int CROSSING = 100;

    // Cyanotype Paper, in the upstream slot order.
    private static final IntList PALETTE = IntList.of(
            0xFF1D4ED8,
            0xFFC2410C,
            0xFF15803D,
            0xFF7E22CE,
            0xFFB91C1C,
            0xFF0E7490,
            0xFFA16207,
            0xFFBE185D,
            0xFF0F766E,
            0xFF4338CA,
            0xFF6D4C1D,
            0xFF4D7C0F,
            0xFF0369A1,
            0xFF9F1239);

    private EdgeColors() {}

    public record GutterSpan(int gutterIndex, String originKey, float minY, float maxY) {}

    public static Object2IntMap<String> compute(List<RoutedEdge> edges, List<GutterSpan> gutterSpans, Set<String> crossingEdgePairs) {
        var byId = new Object2ObjectOpenHashMap<String, RoutedEdge>(edges.size());
        var conflicts = new Object2ObjectLinkedOpenHashMap<String, Object2IntMap<String>>();
        var sameCardNeighbors = new Object2ObjectOpenHashMap<String, Set<String>>();
        for (RoutedEdge edge : edges) {
            byId.put(edge.edgeId(), edge);
            conflicts.computeIfAbsent(edge.fromNodeId(), ignored -> new Object2IntOpenHashMap<>(4));
        }

        // Origins sharing a card must be easy to distinguish.
        Map<String, Set<String>> cardKeys = new Object2ObjectOpenHashMap<>();
        for (RoutedEdge e : edges) {
            String k = e.fromNodeId();
            cardKeys.computeIfAbsent(e.toNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(k);
            cardKeys.computeIfAbsent(e.fromNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(k);
        }
        for (Set<String> group : cardKeys.values()) {
            List<String> list = new ObjectArrayList<>(group);
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    String a = list.get(i);
                    String b = list.get(j);
                    addConflict(conflicts, a, b, SAME_CARD);
                    sameCardNeighbors.computeIfAbsent(a, ignored -> new ObjectOpenHashSet<>()).add(b);
                    sameCardNeighbors.computeIfAbsent(b, ignored -> new ObjectOpenHashSet<>()).add(a);
                }
            }
        }

        // Overlapping trunks in the same gutter.
        var byGutter = new Int2ObjectOpenHashMap<List<GutterSpan>>();
        for (GutterSpan span : gutterSpans) {
            byGutter.computeIfAbsent(span.gutterIndex(), ignored -> new ObjectArrayList<>()).add(span);
        }
        for (List<GutterSpan> spans : byGutter.values()) {
            for (int i = 0; i < spans.size(); i++) {
                GutterSpan a = spans.get(i);
                String ka = a.originKey();
                for (int j = i + 1; j < spans.size(); j++) {
                    GutterSpan b = spans.get(j);
                    String kb = b.originKey();
                    if (!ka.equals(kb) && a.minY() <= b.maxY() + 2.0f && b.minY() <= a.maxY() + 2.0f) {
                        addConflict(conflicts, ka, kb, SAME_GUTTER);
                    }
                }
            }
        }

        // Crossing wires.
        for (String pair : crossingEdgePairs) {
            int sep = pair.indexOf('|');
            if (sep <= 0 || sep >= pair.length() - 1) {
                continue;
            }
            RoutedEdge ea = byId.get(pair.substring(0, sep));
            RoutedEdge eb = byId.get(pair.substring(sep + 1));
            if (ea != null && eb != null) {
                String ka = ea.fromNodeId();
                String kb = eb.fromNodeId();
                if (!ka.equals(kb)) {
                    addConflict(conflicts, ka, kb, CROSSING);
                }
            }
        }

        List<String> order = new ObjectArrayList<>(conflicts.keySet());
        order.sort(
                Comparator.comparingInt((String k) -> sameCardNeighbors.getOrDefault(k, Set.of()).size())
                        .thenComparingInt(k -> conflicts.getOrDefault(k, Object2IntMaps.emptyMap()).size())
                        .reversed()
                        .thenComparing(Comparator.naturalOrder()));

        Object2IntMap<String> assigned = new Object2IntLinkedOpenHashMap<>();
        for (String vertex : order) {
            Object2IntMap<String> nbrs = conflicts.getOrDefault(vertex, Object2IntMaps.emptyMap());
            int bestSlot = 0;
            int bestPenalty = Integer.MAX_VALUE;
            double bestMinDist = -1.0;
            for (int slot = 0; slot < PALETTE.size(); slot++) {
                int pen = penaltyFor(slot, nbrs, assigned);
                double minDist = minPerceptualDistance(slot, nbrs, assigned, PALETTE);
                if (pen < bestPenalty || (pen == bestPenalty && minDist > bestMinDist + 1e-6)) {
                    bestPenalty = pen;
                    bestMinDist = minDist;
                    bestSlot = slot;
                }
            }
            assigned.put(vertex, bestSlot);
        }
        var colors = new Object2IntOpenHashMap<String>(edges.size());
        for (RoutedEdge edge : edges) {
            colors.put(edge.edgeId(), PALETTE.getInt(assigned.getInt(edge.fromNodeId())));
        }
        return Object2IntMaps.unmodifiable(colors);
    }

    private static void addConflict(Map<String, Object2IntMap<String>> map, String a, String b, int weight) {
        if (a.equals(b)) {
            return;
        }
        map.computeIfAbsent(a, ignored -> new Object2IntOpenHashMap<>(4)).mergeInt(b, weight, (int x, int y) -> Math.max(x, y));
        map.computeIfAbsent(b, ignored -> new Object2IntOpenHashMap<>(4)).mergeInt(a, weight, (int x, int y) -> Math.max(x, y));
    }

    private static int penaltyFor(int slot, Object2IntMap<String> nbrs, Object2IntMap<String> assigned) {
        int total = 0;
        for (var e : Object2IntMaps.fastIterable(nbrs)) {
            if (assigned.getOrDefault(e.getKey(), -1) == slot) {
                total += e.getIntValue();
            }
        }
        return total;
    }

    private static double minPerceptualDistance(
                                                int slot,
                                                Object2IntMap<String> nbrs,
                                                Object2IntMap<String> assigned,
                                                IntList palette) {
        int c1 = palette.getInt(slot);
        double min = Double.POSITIVE_INFINITY;
        for (String nbr : nbrs.keySet()) {
            int ns = assigned.getOrDefault(nbr, -1);
            if (ns < 0) {
                continue;
            }
            double d = redmeanDistance(c1, palette.getInt(ns));
            if (d < min) {
                min = d;
            }
        }
        return Double.isFinite(min) ? min : 1000.0;
    }

    /** Fast perceptual weighted-RGB (redmean) distance. */
    private static double redmeanDistance(int argbA, int argbB) {
        int r1 = (argbA >>> 16) & 0xFF;
        int g1 = (argbA >>> 8) & 0xFF;
        int b1 = argbA & 0xFF;
        int r2 = (argbB >>> 16) & 0xFF;
        int g2 = (argbB >>> 8) & 0xFF;
        int b2 = argbB & 0xFF;
        double rMean = (r1 + r2) * 0.5;
        double dr = r1 - r2;
        double dg = g1 - g2;
        double db = b1 - b2;
        return Math.sqrt((2.0 + rMean / 256.0) * dr * dr + 4.0 * dg * dg + (2.0 + (255.0 - rMean) / 256.0) * db * db);
    }
}
