/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Source-based edge coloring engine (v2.4 §5).
 *
 * <p>
 * Never colors edges by {@code ContentType}. Default {@code origin} and {@code port} modes run
 * sticky greedy 14-color graph coloring with conflict priority
 * {@code same-card (10000) > same-gutter (1000) > crossing (100)} and maximize minimum weighted-RGB
 * perceptual distance among already-colored neighbors.
 */
public final class EdgeOriginColorScheme {

    public static final int weightSameCard = 10_000;
    public static final int weightSameGutter = 1_000;
    public static final int weightCrossing = 100;

    private EdgeOriginColorScheme() {}

    public enum SourceRole {
        primary,
        byproduct,
        recycle,
        autoLine,
        external,
        catalyst
    }

    public enum LegendSection {
        external,
        recycle,
        upstream
    }

    public record LegendItem(String key, String label, int color, LegendSection section, int edgeCount) {}

    public record LegendGroup(LegendSection section, List<LegendItem> items) {}

    public record Assignment(
                             FactoryViewOptions.ColorMode mode,
                             Object2IntMap<String> stickySlots,
                             Object2IntMap<String> edgeColors,
                             Map<String, String> edgeKeys,
                             Object2IntMap<String> nodeOriginColors,
                             Object2IntMap<String> nodeSubsystems,
                             List<LegendGroup> legendGroups,
                             int adjacentColorClashes) {

        public int colorForEdge(String edgeId, int fallback) {
            return edgeColors.getOrDefault(edgeId, fallback);
        }

        public String keyForEdge(String edgeId) {
            return edgeKeys.getOrDefault(edgeId, "");
        }

        public int colorForOrigin(String originNodeId, int fallback) {
            return nodeOriginColors.getOrDefault(originNodeId, fallback);
        }

        public boolean isSoloMatch(String edgeId, Set<String> soloKeys) {
            if (soloKeys.isEmpty()) {
                return true;
            }
            return soloKeys.contains(keyForEdge(edgeId));
        }
    }

    /** Minimal edge descriptor passed from {@link FactoryPortLayout} into the coloring pass. */
    public record ColorEdge(
                            String edgeId,
                            String fromNodeId,
                            String fromPortId,
                            String toNodeId,
                            DagEdgeRoute.EdgeKind kind,
                            boolean fromSourceCard,
                            boolean byproduct,
                            boolean loopBack,
                            double consumerUtilization,
                            boolean consumerBottleneck) {

        public SourceRole role() {
            if (kind == DagEdgeRoute.EdgeKind.catalyst) {
                return SourceRole.catalyst;
            }
            if (loopBack || kind == DagEdgeRoute.EdgeKind.loopBack) {
                return SourceRole.recycle;
            }
            if (kind == DagEdgeRoute.EdgeKind.autoLine) {
                return SourceRole.autoLine;
            }
            if (fromSourceCard) {
                return SourceRole.external;
            }
            if (byproduct) {
                return SourceRole.byproduct;
            }
            return SourceRole.primary;
        }
    }

    /** Vertical interval of a trunk inside a gutter used to register same-gutter conflicts. */
    public record GutterSpan(int gutterIndex, String originKey, String portKey, float minY, float maxY) {}

    public static Assignment compute(
                                     FactoryViewOptions.ColorMode mode,
                                     List<ColorEdge> edges,
                                     List<GutterSpan> gutterSpans,
                                     Set<String> crossingEdgePairs,
                                     Map<String, String> nodeLabels,
                                     Object2IntMap<String> previousStickySlots,
                                     CirrusPalette palette) {
        CirrusFactoryPalette fp = palette.factory();
        IntList originPalette = fp.originPalette();
        int paletteSize = originPalette.size();
        Object2IntMap<String> sticky = new Object2IntLinkedOpenHashMap<>();
        if (previousStickySlots != null) {
            sticky.putAll(previousStickySlots);
        }

        Map<String, String> edgeKeys = new Object2ObjectLinkedOpenHashMap<>(edges.size());
        Object2IntMap<String> edgeColors = new Object2IntLinkedOpenHashMap<>(edges.size());
        Object2IntMap<String> nodeOriginColors = new Object2IntLinkedOpenHashMap<>();
        Object2IntMap<String> nodeSubsystems = computeSubsystems(edges);
        int clashes = 0;

        if (mode == FactoryViewOptions.ColorMode.origin || mode == FactoryViewOptions.ColorMode.port) {
            boolean byPort = mode == FactoryViewOptions.ColorMode.port;
            Map<String, ColorEdge> byId = new Object2ObjectOpenHashMap<>(edges.size());
            for (ColorEdge e : edges) {
                byId.put(e.edgeId(), e);
                edgeKeys.put(e.edgeId(), byPort ? e.fromPortId() : e.fromNodeId());
            }
            Map<String, Object2IntMap<String>> conflicts = new Object2ObjectLinkedOpenHashMap<>();
            Map<String, Set<String>> sameCardNeighbors = new Object2ObjectOpenHashMap<>();
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                conflicts.computeIfAbsent(k, ignored -> new Object2IntOpenHashMap<>(4));
            }

            // (a) Same-card conflict (weight 10000): edges touching the same consumer or producer card.
            Map<String, Set<String>> cardKeys = new Object2ObjectOpenHashMap<>();
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                cardKeys.computeIfAbsent(e.toNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(k);
                cardKeys.computeIfAbsent(e.fromNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(k);
            }
            for (Set<String> group : cardKeys.values()) {
                List<String> list = new ObjectArrayList<>(group);
                for (int i = 0; i < list.size(); i++) {
                    for (int j = i + 1; j < list.size(); j++) {
                        String a = list.get(i);
                        String b = list.get(j);
                        addConflict(conflicts, a, b, weightSameCard);
                        sameCardNeighbors.computeIfAbsent(a, ignored -> new ObjectOpenHashSet<>()).add(b);
                        sameCardNeighbors.computeIfAbsent(b, ignored -> new ObjectOpenHashSet<>()).add(a);
                    }
                }
            }

            // (b) Same-gutter overlapping vertical interval (weight 1000).
            var byGutter = new Int2ObjectOpenHashMap<List<GutterSpan>>();
            for (GutterSpan span : gutterSpans) {
                byGutter.computeIfAbsent(span.gutterIndex(), ignored -> new ObjectArrayList<>()).add(span);
            }
            for (List<GutterSpan> spans : byGutter.values()) {
                for (int i = 0; i < spans.size(); i++) {
                    GutterSpan a = spans.get(i);
                    String ka = byPort ? a.portKey() : a.originKey();
                    for (int j = i + 1; j < spans.size(); j++) {
                        GutterSpan b = spans.get(j);
                        String kb = byPort ? b.portKey() : b.originKey();
                        if (!ka.equals(kb) && a.minY() <= b.maxY() + 2.0f && b.minY() <= a.maxY() + 2.0f) {
                            addConflict(conflicts, ka, kb, weightSameGutter);
                        }
                    }
                }
            }

            // (c) Geometric crossing (weight 100).
            for (String pair : crossingEdgePairs) {
                int sep = pair.indexOf('|');
                if (sep <= 0 || sep >= pair.length() - 1) {
                    continue;
                }
                ColorEdge ea = byId.get(pair.substring(0, sep));
                ColorEdge eb = byId.get(pair.substring(sep + 1));
                if (ea != null && eb != null) {
                    String ka = keyOf(ea, byPort);
                    String kb = keyOf(eb, byPort);
                    if (!ka.equals(kb)) {
                        addConflict(conflicts, ka, kb, weightCrossing);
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
                int prev = sticky.getOrDefault(byPort ? "port:" + vertex : vertex, -1);
                if (prev >= 0 && prev < paletteSize && penaltyFor(prev, nbrs, assigned) == 0) {
                    assigned.put(vertex, prev);
                    continue;
                }
                int bestSlot = 0;
                int bestPenalty = Integer.MAX_VALUE;
                double bestMinDist = -1.0;
                for (int slot = 0; slot < paletteSize; slot++) {
                    int pen = penaltyFor(slot, nbrs, assigned);
                    double minDist = minPerceptualDistance(slot, nbrs, assigned, originPalette);
                    if (pen < bestPenalty || (pen == bestPenalty && minDist > bestMinDist + 1e-6)) {
                        bestPenalty = pen;
                        bestMinDist = minDist;
                        bestSlot = slot;
                    }
                }
                assigned.put(vertex, bestSlot);
            }

            for (var e : assigned.object2IntEntrySet()) {
                sticky.put(byPort ? "port:" + e.getKey() : e.getKey(), e.getIntValue());
            }
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                int slot = assigned.getOrDefault(k, 0);
                edgeColors.put(e.edgeId(), fp.originColor(slot));
                nodeOriginColors.putIfAbsent(e.fromNodeId(), fp.originColor(slot));
            }
            Set<String> seenPairs = new ObjectOpenHashSet<>();
            for (Map.Entry<String, Object2IntMap<String>> entry : conflicts.entrySet()) {
                String a = entry.getKey();
                int sa = assigned.getOrDefault(a, -1);
                if (sa < 0) {
                    continue;
                }
                for (String b : entry.getValue().keySet()) {
                    if (a.compareTo(b) < 0) {
                        int sb = assigned.getOrDefault(b, -1);
                        if (sa == sb && seenPairs.add(a + "|" + b)) {
                            clashes++;
                        }
                    }
                }
            }
        } else {
            for (ColorEdge e : edges) {
                String key;
                int color;
                switch (mode) {
                    case sourceRole -> {
                        SourceRole role = e.role();
                        key = "role:" + role.name();
                        color = roleColor(role, fp);
                    }
                    case subsystem -> {
                        int sub = nodeSubsystems.getOrDefault(e.fromNodeId(), 0);
                        key = "sub:" + sub;
                        color = fp.originColor(sub);
                    }
                    case util -> {
                        color = fp.utilizationColor(e.consumerUtilization(), e.consumerBottleneck());
                        key = "util:" + utilBucket(e.consumerUtilization(), e.consumerBottleneck());
                    }
                    default -> {
                        key = e.fromNodeId();
                        color = fp.originColor(Math.floorMod(key.hashCode(), paletteSize));
                    }
                }
                edgeKeys.put(e.edgeId(), key);
                edgeColors.put(e.edgeId(), color);
                nodeOriginColors.putIfAbsent(e.fromNodeId(), color);
            }
        }

        List<LegendGroup> legend = buildLegend(mode, edges, edgeKeys, edgeColors, nodeLabels);
        return new Assignment(
                mode,
                Object2IntMaps.unmodifiable(sticky),
                Object2IntMaps.unmodifiable(edgeColors),
                Collections.unmodifiableMap(edgeKeys),
                Object2IntMaps.unmodifiable(nodeOriginColors),
                Object2IntMaps.unmodifiable(nodeSubsystems),
                legend,
                clashes);
    }

    public static int roleColor(SourceRole role, CirrusFactoryPalette fp) {
        return switch (role) {
            case primary -> fp.sourceRolePrimary();
            case byproduct -> fp.sourceRoleByproduct();
            case recycle -> fp.sourceRoleRecycle();
            case autoLine -> fp.sourceRoleAutoLine();
            case external -> fp.sourceRoleExternal();
            case catalyst -> fp.sourceRoleCatalyst();
        };
    }

    private static String keyOf(ColorEdge e, boolean byPort) {
        return byPort ? e.fromPortId() : e.fromNodeId();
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

    /** Deterministic label-propagation community detection for {@code subsystem} coloring and frames. */
    private static Object2IntMap<String> computeSubsystems(List<ColorEdge> edges) {
        var adj = new Object2ObjectAVLTreeMap<String, Set<String>>();
        for (ColorEdge e : edges) {
            if (e.fromSourceCard()) {
                continue;
            }
            adj.computeIfAbsent(e.fromNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(e.toNodeId());
            adj.computeIfAbsent(e.toNodeId(), ignored -> new ObjectLinkedOpenHashSet<>(4)).add(e.fromNodeId());
        }
        Object2IntMap<String> label = new Object2IntLinkedOpenHashMap<>();
        int idx = 0;
        for (String node : adj.keySet()) {
            label.put(node, idx++);
        }
        for (int iter = 0; iter < 8; iter++) {
            boolean changed = false;
            for (Map.Entry<String, Set<String>> entry : adj.entrySet()) {
                var counts = new Int2IntOpenHashMap(entry.getValue().size());
                for (String nbr : entry.getValue()) {
                    counts.addTo(label.getInt(nbr), 1);
                }
                int best = label.getOrDefault(entry.getKey(), 0);
                int bestCount = 0;
                for (var ce : counts.int2IntEntrySet()) {
                    if (ce.getIntValue() > bestCount || (ce.getIntValue() == bestCount && ce.getIntKey() < best)) {
                        bestCount = ce.getIntValue();
                        best = ce.getIntKey();
                    }
                }
                if (best != label.getOrDefault(entry.getKey(), 0)) {
                    label.put(entry.getKey(), best);
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        var compact = new Int2IntOpenHashMap();
        Object2IntMap<String> result = new Object2IntLinkedOpenHashMap<>();
        for (var e : label.object2IntEntrySet()) {
            int cid = compact.computeIfAbsent(e.getIntValue(), ignored -> compact.size());
            result.put(e.getKey(), cid);
        }
        return result;
    }

    private static String utilBucket(double util, boolean bottleneck) {
        if (bottleneck) {
            return "bottleneck";
        }
        if (util >= 0.85) {
            return "nearFull";
        }
        if (util >= 0.50) {
            return "healthy";
        }
        return "low";
    }

    private static List<LegendGroup> buildLegend(
                                                 FactoryViewOptions.ColorMode mode,
                                                 List<ColorEdge> edges,
                                                 Map<String, String> edgeKeys,
                                                 Object2IntMap<String> edgeColors,
                                                 Map<String, String> nodeLabels) {
        var counts = new Object2IntLinkedOpenHashMap<String>();
        Object2IntMap<String> colors = new Object2IntLinkedOpenHashMap<>();
        Map<String, LegendSection> sections = new Object2ObjectLinkedOpenHashMap<>();
        Map<String, String> labels = new Object2ObjectLinkedOpenHashMap<>();
        for (ColorEdge e : edges) {
            String key = edgeKeys.getOrDefault(e.edgeId(), "");
            if (key.isEmpty()) {
                continue;
            }
            counts.addTo(key, 1);
            colors.putIfAbsent(key, edgeColors.getOrDefault(e.edgeId(), 0));
            LegendSection sec = (e.loopBack() || e.kind() == DagEdgeRoute.EdgeKind.loopBack) ? LegendSection.recycle : (e.fromSourceCard() || FactoryPlanSnapshot.isSourceNodeId(e.fromNodeId()) || e.kind() == DagEdgeRoute.EdgeKind.autoLine) ? LegendSection.external : LegendSection.upstream;
            sections.putIfAbsent(key, sec);
            labels.putIfAbsent(key, legendLabel(mode, e, key, nodeLabels));
        }
        List<LegendGroup> out = new ObjectArrayList<>();
        for (LegendSection sec : LegendSection.values()) {
            List<LegendItem> items = new ObjectArrayList<>();
            for (String key : counts.keySet()) {
                if (sections.get(key) == sec) {
                    items.add(new LegendItem(key, labels.getOrDefault(key, key), colors.getOrDefault(key, 0), sec, counts.getOrDefault(key, 0)));
                }
            }
            if (!items.isEmpty()) {
                out.add(new LegendGroup(sec, List.copyOf(items)));
            }
        }
        return List.copyOf(out);
    }

    private static String legendLabel(
                                      FactoryViewOptions.ColorMode mode,
                                      ColorEdge e,
                                      String key,
                                      Map<String, String> nodeLabels) {
        if (mode == FactoryViewOptions.ColorMode.sourceRole) {
            return switch (e.role()) {
                case primary -> "Primary";
                case byproduct -> "Byproduct";
                case recycle -> "Recycle";
                case autoLine -> "Auto-Line";
                case external -> "External";
                case catalyst -> "Catalyst";
            };
        }
        if (mode == FactoryViewOptions.ColorMode.subsystem) {
            return "Section " + key.replace("sub:", "#");
        }
        if (mode == FactoryViewOptions.ColorMode.util) {
            return key.replace("util:", "");
        }
        String base = nodeLabels.getOrDefault(e.fromNodeId(), e.fromNodeId());
        if (mode == FactoryViewOptions.ColorMode.port) {
            int outIdx = key.indexOf(":out:");
            String res = outIdx >= 0 ? key.substring(outIdx + 5) : "";
            int colon = res.lastIndexOf(':');
            if (colon >= 0) {
                res = res.substring(colon + 1);
            }
            return res.isEmpty() ? base : base + " · " + res;
        }
        return base;
    }
}
