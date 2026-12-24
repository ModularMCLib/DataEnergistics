/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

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
                             Map<String, Integer> stickySlots,
                             Map<String, Integer> edgeColors,
                             Map<String, String> edgeKeys,
                             Map<String, Integer> nodeOriginColors,
                             Map<String, Integer> nodeSubsystems,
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
                                     Map<String, Integer> previousStickySlots,
                                     CirrusPalette palette) {
        CirrusFactoryPalette fp = palette.factory();
        List<Integer> originPalette = fp.originPalette();
        int paletteSize = originPalette.size();
        Map<String, Integer> sticky = new LinkedHashMap<>();
        if (previousStickySlots != null) {
            sticky.putAll(previousStickySlots);
        }

        Map<String, String> edgeKeys = new LinkedHashMap<>(edges.size());
        Map<String, Integer> edgeColors = new LinkedHashMap<>(edges.size());
        Map<String, Integer> nodeOriginColors = new LinkedHashMap<>();
        Map<String, Integer> nodeSubsystems = computeSubsystems(edges);
        int clashes = 0;

        if (mode == FactoryViewOptions.ColorMode.origin || mode == FactoryViewOptions.ColorMode.port) {
            boolean byPort = mode == FactoryViewOptions.ColorMode.port;
            Map<String, ColorEdge> byId = new HashMap<>(edges.size());
            for (ColorEdge e : edges) {
                byId.put(e.edgeId(), e);
                edgeKeys.put(e.edgeId(), byPort ? e.fromPortId() : e.fromNodeId());
            }
            Map<String, Map<String, Integer>> conflicts = new LinkedHashMap<>();
            Map<String, Set<String>> sameCardNeighbors = new HashMap<>();
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                conflicts.computeIfAbsent(k, ignored -> new HashMap<>());
            }

            // (a) Same-card conflict (weight 10000): edges touching the same consumer or producer card.
            Map<String, Set<String>> cardKeys = new HashMap<>();
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                cardKeys.computeIfAbsent(e.toNodeId(), ignored -> new LinkedHashSet<>()).add(k);
                cardKeys.computeIfAbsent(e.fromNodeId(), ignored -> new LinkedHashSet<>()).add(k);
            }
            for (Set<String> group : cardKeys.values()) {
                List<String> list = new ArrayList<>(group);
                for (int i = 0; i < list.size(); i++) {
                    for (int j = i + 1; j < list.size(); j++) {
                        String a = list.get(i);
                        String b = list.get(j);
                        addConflict(conflicts, a, b, weightSameCard);
                        sameCardNeighbors.computeIfAbsent(a, ignored -> new HashSet<>()).add(b);
                        sameCardNeighbors.computeIfAbsent(b, ignored -> new HashSet<>()).add(a);
                    }
                }
            }

            // (b) Same-gutter overlapping vertical interval (weight 1000).
            Map<Integer, List<GutterSpan>> byGutter = new HashMap<>();
            for (GutterSpan span : gutterSpans) {
                byGutter.computeIfAbsent(span.gutterIndex(), ignored -> new ArrayList<>()).add(span);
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

            List<String> order = new ArrayList<>(conflicts.keySet());
            order.sort(
                    Comparator.comparingInt((String k) -> sameCardNeighbors.getOrDefault(k, Set.of()).size())
                            .thenComparingInt(k -> conflicts.getOrDefault(k, Map.of()).size())
                            .reversed()
                            .thenComparing(Comparator.naturalOrder()));

            Map<String, Integer> assigned = new LinkedHashMap<>();
            for (String vertex : order) {
                Map<String, Integer> nbrs = conflicts.getOrDefault(vertex, Map.of());
                Integer prev = sticky.get(byPort ? "port:" + vertex : vertex);
                if (prev != null && prev >= 0 && prev < paletteSize && penaltyFor(prev, nbrs, assigned) == 0) {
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

            for (Map.Entry<String, Integer> e : assigned.entrySet()) {
                sticky.put(byPort ? "port:" + e.getKey() : e.getKey(), e.getValue());
            }
            for (ColorEdge e : edges) {
                String k = keyOf(e, byPort);
                int slot = assigned.getOrDefault(k, 0);
                edgeColors.put(e.edgeId(), fp.originColor(slot));
                nodeOriginColors.putIfAbsent(e.fromNodeId(), fp.originColor(slot));
            }
            Set<String> seenPairs = new HashSet<>();
            for (Map.Entry<String, Map<String, Integer>> entry : conflicts.entrySet()) {
                String a = entry.getKey();
                Integer sa = assigned.get(a);
                if (sa == null) {
                    continue;
                }
                for (String b : entry.getValue().keySet()) {
                    if (a.compareTo(b) < 0) {
                        Integer sb = assigned.get(b);
                        if (sb != null && sa.intValue() == sb.intValue() && seenPairs.add(a + "|" + b)) {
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
                Collections.unmodifiableMap(sticky),
                Collections.unmodifiableMap(edgeColors),
                Collections.unmodifiableMap(edgeKeys),
                Collections.unmodifiableMap(nodeOriginColors),
                Collections.unmodifiableMap(nodeSubsystems),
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

    private static void addConflict(Map<String, Map<String, Integer>> map, String a, String b, int weight) {
        if (a.equals(b)) {
            return;
        }
        map.computeIfAbsent(a, ignored -> new HashMap<>()).merge(b, weight, Math::max);
        map.computeIfAbsent(b, ignored -> new HashMap<>()).merge(a, weight, Math::max);
    }

    private static int penaltyFor(int slot, Map<String, Integer> nbrs, Map<String, Integer> assigned) {
        int total = 0;
        for (Map.Entry<String, Integer> e : nbrs.entrySet()) {
            Integer ns = assigned.get(e.getKey());
            if (ns != null && ns == slot) {
                total += e.getValue();
            }
        }
        return total;
    }

    private static double minPerceptualDistance(
                                                int slot,
                                                Map<String, Integer> nbrs,
                                                Map<String, Integer> assigned,
                                                List<Integer> palette) {
        int c1 = palette.get(slot);
        double min = Double.POSITIVE_INFINITY;
        for (String nbr : nbrs.keySet()) {
            Integer ns = assigned.get(nbr);
            if (ns == null) {
                continue;
            }
            double d = redmeanDistance(c1, palette.get(ns));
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
    private static Map<String, Integer> computeSubsystems(List<ColorEdge> edges) {
        TreeMap<String, Set<String>> adj = new TreeMap<>();
        for (ColorEdge e : edges) {
            if (e.fromSourceCard()) {
                continue;
            }
            adj.computeIfAbsent(e.fromNodeId(), ignored -> new LinkedHashSet<>()).add(e.toNodeId());
            adj.computeIfAbsent(e.toNodeId(), ignored -> new LinkedHashSet<>()).add(e.fromNodeId());
        }
        Map<String, Integer> label = new LinkedHashMap<>();
        int idx = 0;
        for (String node : adj.keySet()) {
            label.put(node, idx++);
        }
        for (int iter = 0; iter < 8; iter++) {
            boolean changed = false;
            for (Map.Entry<String, Set<String>> entry : adj.entrySet()) {
                Map<Integer, Integer> counts = new TreeMap<>();
                for (String nbr : entry.getValue()) {
                    Integer nl = label.get(nbr);
                    if (nl != null) {
                        counts.merge(nl, 1, Integer::sum);
                    }
                }
                int best = label.getOrDefault(entry.getKey(), 0);
                int bestCount = 0;
                for (Map.Entry<Integer, Integer> ce : counts.entrySet()) {
                    if (ce.getValue() > bestCount || (ce.getValue() == bestCount && ce.getKey() < best)) {
                        bestCount = ce.getValue();
                        best = ce.getKey();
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
        Map<Integer, Integer> compact = new LinkedHashMap<>();
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : label.entrySet()) {
            int cid = compact.computeIfAbsent(e.getValue(), ignored -> compact.size());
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
                                                 Map<String, Integer> edgeColors,
                                                 Map<String, String> nodeLabels) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Integer> colors = new LinkedHashMap<>();
        Map<String, LegendSection> sections = new LinkedHashMap<>();
        Map<String, String> labels = new LinkedHashMap<>();
        for (ColorEdge e : edges) {
            String key = edgeKeys.getOrDefault(e.edgeId(), "");
            if (key.isEmpty()) {
                continue;
            }
            counts.merge(key, 1, Integer::sum);
            colors.putIfAbsent(key, edgeColors.getOrDefault(e.edgeId(), 0));
            LegendSection sec = (e.loopBack() || e.kind() == DagEdgeRoute.EdgeKind.loopBack) ? LegendSection.recycle : (e.fromSourceCard() || FactoryPlanSnapshot.isSourceNodeId(e.fromNodeId()) || e.kind() == DagEdgeRoute.EdgeKind.autoLine) ? LegendSection.external : LegendSection.upstream;
            sections.putIfAbsent(key, sec);
            labels.putIfAbsent(key, legendLabel(mode, e, key, nodeLabels));
        }
        List<LegendGroup> out = new ArrayList<>();
        for (LegendSection sec : LegendSection.values()) {
            List<LegendItem> items = new ArrayList<>();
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
