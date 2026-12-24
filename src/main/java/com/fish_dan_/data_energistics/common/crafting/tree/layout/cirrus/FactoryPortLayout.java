/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.floats.FloatList;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2DoubleLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import it.unimi.dsi.fastutil.objects.Object2FloatMaps;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Port-level Sugiyama layout engine for Factory Planner Mode (v2.4 spec §4).
 *
 * <p>
 * Implements Tarjan SCC + {@code loopBack} marking, ALAP layering with digester pull-back,
 * shared-per-{@code (outputPort, col)} long-edge dummy nodes, 20-round port-level barycenter with
 * adjacent transpose (intra-cluster port reordering only), 22-round asymmetric PAV Y-assignment
 * ({@code 3.0 / 0.05}) + 4-round bidirectional exact snap, interval-colored gutter lanes with
 * T-junctions, bottom loopback lanes, and start-of-trunk label collision avoidance.
 *
 * <p>
 * All 4 LOD tiers share the exact same world coordinates {@code (x, y, width, height)} and
 * {@link FactoryPortAnchor.PortAnchor} offsets (zero relayout across zoom).
 */
public final class FactoryPortLayout {

    public static final float cardWidth = 256.0f;
    public static final float cardPadX = 6.0f;
    public static final float flowBridgeWidth = 24.0f;
    public static final float ioColumnWidth = (cardWidth - cardPadX * 2.0f - flowBridgeWidth) * 0.5f;
    public static final float headerHeight = 38.0f;
    public static final float ioPadTop = 4.0f;
    public static final float ioPadBottom = 4.0f;
    public static final float clusterHeaderHeight = 3.0f;
    public static final float portRowHeight = 26.0f;
    public static final float clusterPadBottom = 3.0f;
    public static final float clusterGap = 6.0f;
    public static final float valueBandHeight = 20.0f;
    public static final float contextStripHeight = 24.0f;
    public static final float sourceCardWidth = 158.0f;
    public static final float sourceCardHeight = 38.0f;

    public static final float multiSourceCompactSpan = 9.0f;
    public static final float multiSourceMaxPinSpan = 16.0f;

    private static final float sourceGapY = 10.0f;
    private static final float machineGapY = 14.0f;
    private static final float dummyGapY = 6.0f;
    private static final float labelCorridorWidth = 54.0f;
    private static final float laneStepX = 8.0f;
    private static final float gutterMinWidth = 88.0f;
    private static final float gutterRightPad = 24.0f;
    private static final float loopLaneBasePad = 20.0f;
    private static final float loopLaneStepY = 14.0f;
    private static final float loopStubX = 20.0f;
    private static final int barycenterRounds = 20;
    private static final int pavRounds = 22;
    private static final int snapRounds = 4;

    private FactoryPortLayout() {}

    /** Laid-out machine card or independent {@link FactoryPortAnchor.SourceCardModel}. */
    public record NodePlacement(
                                String nodeId,
                                boolean sourceCard,
                                FactoryPlanSnapshot.@Nullable FactoryStep step,
                                FactoryPortAnchor.@Nullable SourceCardModel source,
                                int layer,
                                int orderInLayer,
                                float x,
                                float y,
                                float width,
                                float height,
                                float ioHeight,
                                float contextHeight,
                                List<FactoryPortAnchor.ClusterBox> inputClusters,
                                List<FactoryPortAnchor.ClusterBox> outputClusters,
                                Map<String, FactoryPortAnchor.PortAnchor> portsById) {

        public float maxX() {
            return x + width;
        }

        public float maxY() {
            return y + height;
        }

        public float centerX() {
            return x + width * 0.5f;
        }

        public float centerY() {
            return y + height * 0.5f;
        }

        public FactoryPortAnchor.@Nullable PortAnchor singleSourcePort() {
            for (FactoryPortAnchor.ClusterBox c : outputClusters) {
                if (!c.ports().isEmpty()) {
                    return c.ports().get(0);
                }
            }
            return null;
        }
    }

    /** Routed orthogonal polyline edge between two exact port anchors (never {@code EdgeKind.machine}). */
    public record RoutedEdge(
                             String edgeId,
                             String fromNodeId,
                             String fromPortId,
                             String toNodeId,
                             String toPortId,
                             StackKey resource,
                             DagEdgeRoute.EdgeKind kind,
                             boolean fromSourceCard,
                             boolean byproduct,
                             boolean loopBack,
                             double ratePerSecond,
                             long catalystPerMachine,
                             List<FloatPos> points,
                             int bends,
                             boolean multiSourceTarget,
                             int multiSourceCount,
                             boolean primaryLabelEdge,
                             float labelX,
                             float labelY) {

        public boolean isStraight() {
            return bends == 0 && !loopBack;
        }
    }

    /** Directional PCB T-junction (or 4-way cross when {@code branchDx == 0 && branchDy == 0}) on a shared trunk. */
    public record TeePoint(float x, float y, float trunkDx, float trunkDy, float branchDx, float branchDy) {}

    /** Shared vertical trunk segment inside a gutter for T-junction bundling. */
    public record TrunkSegment(
                               String netKey,
                               String fromPortId,
                               String fromNodeId,
                               String representativeEdgeId,
                               int gutterIndex,
                               float x,
                               float minY,
                               float maxY,
                               List<FloatPos> branchStubs,
                               List<FloatPos> teeDots,
                               List<TeePoint> tees) {}

    /** Parallel multi-source pin header anchored flush on a target input port's card edge (M7). */
    public record MultiSourceJunction(
                                      String portId,
                                      String nodeId,
                                      float x,
                                      float y,
                                      List<String> originKeys,
                                      FloatList pinYs) {}

    /** Non-overlapping edge rate label anchor. */
    public record EdgeLabel(
                            String edgeId,
                            String fromPortId,
                            String fromNodeId,
                            StackKey resource,
                            double ratePerSecond,
                            long catalystPerMachine,
                            boolean catalyst,
                            boolean trunkLabel,
                            boolean loopBack,
                            boolean bottleneck,
                            float x,
                            float y) {}

    /** Real-time layout quality metrics reported in the bottom strip and tests (v2 §4). */
    public record QualityMetrics(
                                 int machineCount,
                                 int sourceCardCount,
                                 int edgeCount,
                                 double straightRatio,
                                 int visualCrossings,
                                 int rawCrossings,
                                 int totalBends,
                                 int maxLanes,
                                 int adjacentColorClashes,
                                 int nodeOverlaps) {

        public static final QualityMetrics empty = new QualityMetrics(0, 0, 0, 1.0, 0, 0, 0, 0, 0, 0);
    }

    /** Complete layout + source-coloring bundle for a solved {@link FactoryPlanSnapshot}. */
    public record LayoutResult(
                               FactoryPlanSnapshot snapshot,
                               FactoryViewOptions options,
                               List<NodePlacement> nodes,
                               Map<String, NodePlacement> nodesById,
                               List<RoutedEdge> edges,
                               List<TrunkSegment> trunks,
                               List<MultiSourceJunction> multiSourceJunctions,
                               List<EdgeLabel> labels,
                               EdgeOriginColorScheme.Assignment coloring,
                               QualityMetrics metrics,
                               float contentMinX,
                               float contentMinY,
                               float contentMaxX,
                               float contentMaxY) {

        public boolean isEmpty() {
            return nodes.isEmpty();
        }
    }

    public static LayoutResult compute(
                                       FactoryPlanSnapshot snapshot,
                                       FactoryViewOptions options,
                                       Map<String, FloatPos> manualOffsets,
                                       Map<String, String> nodeLabels,
                                       Object2IntMap<String> previousStickySlots,
                                       CirrusPalette palette) {
        Objects.requireNonNull(snapshot, "snapshot");
        FactoryViewOptions opts = options == null ? FactoryViewOptions.defaults : options;
        Map<String, FloatPos> offsets = manualOffsets == null ? Map.of() : manualOffsets;
        Map<String, String> labelsMap = nodeLabels == null ? Map.of() : nodeLabels;
        CirrusPalette pal = Objects.requireNonNull(palette, "palette");

        float ctxH = opts.contextStripMode() == FactoryViewOptions.ContextStripMode.hidden ? 0.0f : contextStripHeight;
        if (snapshot.steps().isEmpty() && snapshot.netInputRatesPerSecond().isEmpty()) {
            EdgeOriginColorScheme.Assignment emptyColor = EdgeOriginColorScheme.compute(
                    opts.colorMode(),
                    List.of(),
                    List.of(),
                    Set.of(),
                    labelsMap,
                    previousStickySlots,
                    pal);
            return new LayoutResult(
                    snapshot,
                    opts,
                    List.of(),
                    Map.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    emptyColor,
                    QualityMetrics.empty,
                    0,
                    0,
                    0,
                    0);
        }

        // Index byproducts by (producerStepId, resource)
        Map<String, FactoryPlanSnapshot.FactoryByproduct> byproductMap = new Object2ObjectOpenHashMap<>();
        for (FactoryPlanSnapshot.FactoryByproduct bp : snapshot.byproducts()) {
            byproductMap.put(bp.producerStepId() + "|" + bp.resource().canonicalKey(), bp);
        }
        Map<String, FactoryPlanSnapshot.FactoryStep> stepById = new Object2ObjectLinkedOpenHashMap<>();
        for (FactoryPlanSnapshot.FactoryStep s : snapshot.steps()) {
            stepById.put(s.stepId(), s);
        }

        // Count consumers per source card & collect incoming links
        Map<String, Set<String>> sourceConsumers = new Object2ObjectLinkedOpenHashMap<>();
        var sourceRates = new Object2DoubleLinkedOpenHashMap<String>();
        var sourceOneTime = new Object2LongLinkedOpenHashMap<String>();
        Map<String, StackKey> sourceResources = new Object2ObjectLinkedOpenHashMap<>();
        Map<String, FactoryPlanSnapshot.SourceKind> sourceKinds = new Object2ObjectLinkedOpenHashMap<>();

        for (var e : snapshot.netInputRatesPerSecond().object2DoubleEntrySet()) {
            if (e.getDoubleValue() <= 1e-12) {
                continue;
            }
            String sid = FactoryPlanSnapshot.sourceNodeId(e.getKey());
            sourceResources.put(sid, e.getKey());
            sourceRates.put(sid, e.getDoubleValue());
            sourceKinds.put(sid, snapshot.inputSourceKinds().getOrDefault(e.getKey(), FactoryPlanSnapshot.SourceKind.rawWorld));
        }

        // Build provisional raw links
        List<RawLink> rawLinks = new ObjectArrayList<>();
        for (FactoryPlanSnapshot.FactoryStep step : snapshot.steps()) {
            for (var ie : step.incomingLinks().object2ObjectEntrySet()) {
                StackKey res = ie.getKey();
                for (FactoryPlanSnapshot.FlowLink fl : ie.getValue()) {
                    if (fl.ratePerSecond() <= 1e-12) {
                        continue;
                    }
                    String fromId = fl.fromNodeId();
                    boolean isSrc = fl.fromSourceCard() || FactoryPlanSnapshot.isSourceNodeId(fromId);
                    if (isSrc) {
                        sourceResources.putIfAbsent(fromId, res);
                        sourceRates.mergeDouble(fromId, fl.ratePerSecond(), Math::max);
                        sourceKinds.putIfAbsent(
                                fromId,
                                snapshot.inputSourceKinds().getOrDefault(res, FactoryPlanSnapshot.SourceKind.rawWorld));
                        sourceConsumers.computeIfAbsent(fromId, ignored -> new ObjectLinkedOpenHashSet<>(2)).add(step.stepId());
                    } else if (!stepById.containsKey(fromId)) {
                        continue;
                    }
                    rawLinks.add(new RawLink(fromId, isSrc, step.stepId(), res, false, fl.byproduct(), fl.ratePerSecond(), 0L));
                }
            }
            // Fallback for synthetic snapshots lacking incomingLinks
            for (var inEntry : step.inputRatesPerSecond().object2DoubleEntrySet()) {
                StackKey res = inEntry.getKey();
                if (inEntry.getDoubleValue() <= 1e-12) {
                    continue;
                }
                List<FactoryPlanSnapshot.FlowLink> existing = step.incomingLinks().get(res);
                if (existing != null && !existing.isEmpty()) {
                    continue;
                }
                String producer = findSingleProducer(snapshot.steps(), res, step.stepId());
                if (producer != null) {
                    rawLinks.add(new RawLink(producer, false, step.stepId(), res, false, false, inEntry.getDoubleValue(), 0L));
                } else {
                    String sid = FactoryPlanSnapshot.sourceNodeId(res);
                    if (sourceResources.containsKey(sid)) {
                        sourceConsumers.computeIfAbsent(sid, ignored -> new ObjectLinkedOpenHashSet<>(2)).add(step.stepId());
                        rawLinks.add(new RawLink(sid, true, step.stepId(), res, false, false, inEntry.getDoubleValue(), 0L));
                    }
                }
            }
            // Catalysts (rendered in dedicated catalyst cluster, connected via EdgeKind.catalyst)
            for (FactoryPlanSnapshot.CatalystRequirement cat : step.catalysts()) {
                if (cat.perMachine() <= 0L) {
                    continue;
                }
                String sid = FactoryPlanSnapshot.sourceNodeId(cat.resource());
                sourceResources.putIfAbsent(sid, cat.resource());
                sourceOneTime.mergeLong(sid, Math.max(cat.totalNeeded(), cat.perMachine()), Math::max);
                sourceKinds.putIfAbsent(sid, FactoryPlanSnapshot.SourceKind.tool);
                sourceConsumers.computeIfAbsent(sid, ignored -> new ObjectLinkedOpenHashSet<>(2)).add(step.stepId());
                rawLinks.add(new RawLink(sid, true, step.stepId(), cat.resource(), true, false, 0.0, cat.perMachine()));
            }
        }

        // Determine which source cards are inlined (only when option is on & exactly 1 consumer & not autoLine)
        Set<String> inlinedSources = new ObjectOpenHashSet<>();
        if (opts.inlineSingleUseSources()) {
            for (Map.Entry<String, Set<String>> e : sourceConsumers.entrySet()) {
                String sid = e.getKey();
                FactoryPlanSnapshot.SourceKind sk = sourceKinds.getOrDefault(sid, FactoryPlanSnapshot.SourceKind.rawWorld);
                if (e.getValue().size() == 1 && sk != FactoryPlanSnapshot.SourceKind.autoLine) {
                    inlinedSources.add(sid);
                }
            }
        }

        // Build consumer lookup for output ports (to sort consumed byproducts ahead of unconsumed sinks)
        Set<String> consumedOutputs = new ObjectOpenHashSet<>();
        for (RawLink rl : rawLinks) {
            if (!rl.fromSourceCard) {
                consumedOutputs.add(rl.fromNodeId + "|" + rl.resource.canonicalKey());
            }
        }

        // Track incoming edges per (toNodeId, resource, catalyst)
        Map<String, List<RawLink>> incomingByPortKey = new Object2ObjectOpenHashMap<>();
        for (RawLink rl : rawLinks) {
            if (rl.fromSourceCard && inlinedSources.contains(rl.fromNodeId)) {
                continue;
            }
            String pk = rl.toNodeId + "|" + rl.resource.canonicalKey() + "|" + rl.catalyst;
            incomingByPortKey.computeIfAbsent(pk, ignored -> new ObjectArrayList<>(2)).add(rl);
        }

        // Construct mutable layout nodes
        Map<String, LayoutNode> nodesById = new Object2ObjectLinkedOpenHashMap<>();
        List<LayoutNode> machineNodes = new ObjectArrayList<>();
        List<LayoutNode> sourceNodes = new ObjectArrayList<>();

        for (FactoryPlanSnapshot.FactoryStep step : snapshot.steps()) {
            List<MutableCluster> inClusters = buildInputClusters(step, incomingByPortKey, inlinedSources, sourceKinds, rawLinks);
            List<MutableCluster> outClusters = buildOutputClusters(step, snapshot, byproductMap, consumedOutputs);
            LayoutNode ln = LayoutNode.machine(step, inClusters, outClusters, ctxH);
            ln.recomputePortOffsets();
            nodesById.put(ln.id, ln);
            machineNodes.add(ln);
        }

        for (Map.Entry<String, StackKey> se : sourceResources.entrySet()) {
            String sid = se.getKey();
            if (inlinedSources.contains(sid)) {
                continue;
            }
            Set<String> cons = sourceConsumers.getOrDefault(sid, Set.of());
            if (cons.isEmpty() && !snapshot.netInputRatesPerSecond().containsKey(se.getValue())) {
                continue;
            }
            StackKey res = se.getValue();
            FactoryPlanSnapshot.SourceKind kind = sourceKinds.getOrDefault(sid, FactoryPlanSnapshot.SourceKind.rawWorld);
            double rate = sourceRates.getOrDefault(sid, 0.0);
            long oneTime = sourceOneTime.getOrDefault(sid, 0L);
            PresentationGroup grp = FactoryPortAnchor.resolveGroup(res, false, kind == FactoryPlanSnapshot.SourceKind.tool && rate <= 1e-12);
            FactoryPortAnchor.PortShape shape = FactoryPortAnchor.shapeFor(grp, res, kind == FactoryPlanSnapshot.SourceKind.tool && rate <= 1e-12);
            FactoryPortAnchor.SourceCardModel model = new FactoryPortAnchor.SourceCardModel(sid, res, kind, rate, oneTime, cons.size(), shape);
            LayoutNode sn = LayoutNode.source(model, grp, !cons.isEmpty());
            nodesById.put(sn.id, sn);
            sourceNodes.add(sn);
        }

        // Deduplicate edges
        Map<String, MutableEdge> edgeDedup = new Object2ObjectLinkedOpenHashMap<>();
        int edgeSeq = 0;
        for (RawLink rl : rawLinks) {
            if (rl.fromSourceCard && inlinedSources.contains(rl.fromNodeId)) {
                continue;
            }
            LayoutNode from = nodesById.get(rl.fromNodeId);
            LayoutNode to = nodesById.get(rl.toNodeId);
            if (from == null || to == null) {
                continue;
            }
            String fromPortId = rl.fromSourceCard ? FactoryPortAnchor.portId(from.id, false, rl.resource) : findOrCreatePortId(from, false, rl.resource, false);
            String toPortId = findOrCreatePortId(to, true, rl.resource, rl.catalyst);
            if (fromPortId == null || toPortId == null) {
                continue;
            }
            String dedupKey = fromPortId + "->" + toPortId;
            MutableEdge existing = edgeDedup.get(dedupKey);
            if (existing != null) {
                existing.ratePerSecond += rl.ratePerSecond;
                existing.catalystPerMachine = Math.max(existing.catalystPerMachine, rl.catalystPerMachine);
                existing.byproduct = existing.byproduct && rl.byproduct;
                continue;
            }
            DagEdgeRoute.EdgeKind kind;
            if (rl.catalyst) {
                kind = DagEdgeRoute.EdgeKind.catalyst;
            } else if (rl.fromSourceCard && sourceKinds.get(rl.fromNodeId) == FactoryPlanSnapshot.SourceKind.autoLine) {
                kind = DagEdgeRoute.EdgeKind.autoLine;
            } else {
                kind = DagEdgeRoute.EdgeKind.material;
            }
            MutableEdge me = new MutableEdge(
                    "e" + (edgeSeq++),
                    from.id,
                    fromPortId,
                    to.id,
                    toPortId,
                    rl.resource,
                    kind,
                    rl.fromSourceCard,
                    rl.byproduct,
                    rl.ratePerSecond,
                    rl.catalystPerMachine);
            edgeDedup.put(dedupKey, me);
        }
        List<MutableEdge> edges = new ObjectArrayList<>(edgeDedup.values());

        // Stage 1: Tarjan SCC + anchored Feedback Arc Set loopBack marking on machine nodes
        markSccAndLoopBacks(machineNodes, sourceNodes, edges, snapshot);

        // Stage 2: ALAP layering + digester pull-back + source placement
        int numLayers = assignLayers(machineNodes, sourceNodes, edges, snapshot);

        // Stage 3: Insert shared-per-(fromPortId, col) dummy nodes for long non-loopBack edges
        Map<String, LayoutNode> allNodes = new Object2ObjectLinkedOpenHashMap<>(nodesById);
        List<List<LayoutNode>> columns = new ObjectArrayList<>(numLayers);
        for (int c = 0; c < numLayers; c++) {
            columns.add(new ObjectArrayList<>());
        }
        for (LayoutNode n : nodesById.values()) {
            columns.get(n.layer).add(n);
        }
        Map<String, LayoutNode> dummyByPortAndCol = new Object2ObjectOpenHashMap<>();
        List<SegmentHop> hops = new ObjectArrayList<>();
        for (MutableEdge e : edges) {
            if (e.loopBack) {
                continue;
            }
            LayoutNode u = nodesById.get(e.fromNodeId);
            LayoutNode v = nodesById.get(e.toNodeId);
            if (u == null || v == null || v.layer <= u.layer) {
                e.loopBack = true;
                if (e.kind == DagEdgeRoute.EdgeKind.material || e.kind == DagEdgeRoute.EdgeKind.cycleTransfer) {
                    e.kind = DagEdgeRoute.EdgeKind.loopBack;
                }
                continue;
            }
            LayoutNode curr = u;
            String currPort = e.fromPortId;
            for (int c = u.layer + 1; c < v.layer; c++) {
                String dKey = e.fromPortId + "@" + c;
                LayoutNode dummy = dummyByPortAndCol.get(dKey);
                if (dummy == null) {
                    dummy = LayoutNode.dummy("dum:" + dKey, c);
                    dummyByPortAndCol.put(dKey, dummy);
                    allNodes.put(dummy.id, dummy);
                    columns.get(c).add(dummy);
                }
                String dPort = dummy.id + ":p";
                SegmentHop hop = new SegmentHop(e, c - 1, curr.id, currPort, dummy.id, dPort);
                hops.add(hop);
                e.hops.add(hop);
                curr = dummy;
                currPort = dPort;
            }
            SegmentHop lastHop = new SegmentHop(e, v.layer - 1, curr.id, currPort, v.id, e.toPortId);
            hops.add(lastHop);
            e.hops.add(lastHop);
        }

        // Index adjacency hops for fast barycenter / PAV
        Map<String, List<SegmentHop>> outHops = new Object2ObjectOpenHashMap<>();
        Map<String, List<SegmentHop>> inHops = new Object2ObjectOpenHashMap<>();
        for (SegmentHop h : hops) {
            outHops.computeIfAbsent(h.fromId, ignored -> new ObjectArrayList<>(2)).add(h);
            inHops.computeIfAbsent(h.toId, ignored -> new ObjectArrayList<>(2)).add(h);
        }

        // Initial deterministic sort within each column
        for (List<LayoutNode> col : columns) {
            col.sort(Comparator.comparingInt((LayoutNode n) -> n.kindRank()).thenComparing(n -> n.id));
            stackColumnInitial(col);
        }

        // Stage 4: 20-round port-level barycenter + intra-cluster port reorder + adjacent transpose
        for (int round = 0; round < barycenterRounds; round++) {
            boolean forward = (round % 2 == 0);
            if (forward) {
                for (int c = 1; c < numLayers; c++) {
                    orderColumn(columns.get(c), true, allNodes, inHops, outHops);
                }
            } else {
                for (int c = numLayers - 2; c >= 0; c--) {
                    orderColumn(columns.get(c), false, allNodes, inHops, outHops);
                }
            }
            for (List<LayoutNode> col : columns) {
                reorderPortsInsideClusters(col, allNodes, inHops, outHops);
            }
            for (int c = 0; c < numLayers; c++) {
                adjacentTranspose(columns.get(c), allNodes, inHops, outHops);
            }
        }

        // Stage 5: 22-round asymmetric PAV Y-assignment + 4-round bidirectional exact snap
        for (int round = 0; round < pavRounds; round++) {
            boolean forward = (round % 2 == 0);
            if (forward) {
                for (int c = 0; c < numLayers; c++) {
                    assignColumnYPav(columns.get(c), allNodes, inHops, outHops);
                }
            } else {
                for (int c = numLayers - 1; c >= 0; c--) {
                    assignColumnYPav(columns.get(c), allNodes, inHops, outHops);
                }
            }
        }
        for (int round = 0; round < snapRounds; round++) {
            boolean rightToLeft = (round % 2 == 0);
            if (rightToLeft) {
                for (int c = numLayers - 2; c >= 0; c--) {
                    snapColumnY(columns.get(c), true, allNodes, inHops, outHops);
                }
            } else {
                for (int c = 1; c < numLayers; c++) {
                    snapColumnY(columns.get(c), false, allNodes, inHops, outHops);
                }
            }
        }

        // Normalize Y so top real node sits at 0
        float minY = Float.POSITIVE_INFINITY;
        for (LayoutNode n : allNodes.values()) {
            if (n.y < minY) {
                minY = n.y;
            }
        }
        if (Float.isFinite(minY)) {
            for (LayoutNode n : allNodes.values()) {
                n.y -= minY;
            }
        }

        // Apply manual node offsets to real nodes
        for (LayoutNode n : nodesById.values()) {
            FloatPos off = offsets.get(n.id);
            if (off != null) {
                n.manualDx = (float) off.x();
                n.manualDy = (float) off.y();
                n.y += n.manualDy;
            }
        }

        // Stage 6: Column widths & interval-colored gutter lanes
        float[] colWidths = new float[numLayers];
        for (int c = 0; c < numLayers; c++) {
            float maxW = 0.0f;
            for (LayoutNode n : columns.get(c)) {
                maxW = Math.max(maxW, n.width);
            }
            colWidths[c] = maxW;
        }
        int numGutters = Math.max(0, numLayers - 1);
        List<Map<String, GutterNet>> gutterNets = new ObjectArrayList<>(numGutters);
        int[] gutterLaneCounts = new int[numGutters];
        int maxLanes = 0;
        for (int g = 0; g < numGutters; g++) {
            gutterNets.add(new Object2ObjectLinkedOpenHashMap<>());
        }
        for (SegmentHop h : hops) {
            if (h.gutter < 0 || h.gutter >= numGutters) {
                continue;
            }
            String netKey = opts.bundleTrunks() ? h.edge.fromPortId : h.edge.id;
            GutterNet net = gutterNets.get(h.gutter).computeIfAbsent(netKey, k -> new GutterNet(k, h.edge));
            net.hops.add(h);
        }
        for (int g = 0; g < numGutters; g++) {
            int lanes = assignGutterLanes(gutterNets.get(g).values(), allNodes);
            gutterLaneCounts[g] = lanes;
            maxLanes = Math.max(maxLanes, lanes);
        }

        float[] colX = new float[numLayers];
        float[] gutterX = new float[numGutters];
        float[] gutterW = new float[numGutters];
        float cursorX = 0.0f;
        for (int c = 0; c < numLayers; c++) {
            colX[c] = cursorX;
            cursorX += colWidths[c];
            if (c < numGutters) {
                gutterX[c] = cursorX;
                float gw = Math.max(gutterMinWidth, labelCorridorWidth + gutterLaneCounts[c] * laneStepX + gutterRightPad);
                gutterW[c] = gw;
                cursorX += gw;
            }
        }

        // Assign final X coordinates (source cards right-aligned flush to gutter per v2 D4!)
        for (int c = 0; c < numLayers; c++) {
            int ord = 0;
            for (LayoutNode n : columns.get(c)) {
                n.orderInLayer = ord++;
                if (n.isSource) {
                    n.x = colX[c] + colWidths[c] - n.width + n.manualDx;
                } else if (n.isDummy) {
                    n.x = colX[c] + colWidths[c] * 0.5f;
                } else {
                    n.x = colX[c] + n.manualDx;
                }
            }
        }

        // Assign final trunk lane X coordinates first so multi-source pin ordering and trunk tees share exact coords.
        for (int g = 0; g < numGutters; g++) {
            float laneBaseX = gutterX[g] + labelCorridorWidth;
            for (GutterNet net : gutterNets.get(g).values()) {
                if (net.laneIndex >= 0) {
                    net.laneX = laneBaseX + net.laneIndex * laneStepX;
                }
            }
        }

        // Update port connection states on real nodes
        Map<String, List<String>> originKeysByInputPort = new Object2ObjectOpenHashMap<>();
        Set<String> connectedPorts = new ObjectOpenHashSet<>();
        for (MutableEdge e : edges) {
            connectedPorts.add(e.fromPortId);
            connectedPorts.add(e.toPortId);
            originKeysByInputPort.computeIfAbsent(e.toPortId, ignored -> new ObjectArrayList<>(2)).add(e.fromNodeId);
        }

        List<NodePlacement> finalNodes = new ObjectArrayList<>(nodesById.size());
        Map<String, NodePlacement> finalNodesById = new Object2ObjectLinkedOpenHashMap<>(nodesById.size());
        float maxRealBottom = 0.0f;
        for (LayoutNode n : nodesById.values()) {
            NodePlacement np = n.freeze(connectedPorts, originKeysByInputPort);
            finalNodes.add(np);
            finalNodesById.put(np.nodeId(), np);
            maxRealBottom = Math.max(maxRealBottom, np.maxY());
        }

        // Stage 7: Loopback lanes + M7 parallel multi-source pin allocation (crossing-free top-to-bottom order)
        List<MutableEdge> loopEdges = new ObjectArrayList<>();
        for (MutableEdge e : edges) {
            if (e.loopBack) {
                loopEdges.add(e);
            }
        }
        loopEdges.sort(Comparator.comparingInt(e -> {
            LayoutNode u = nodesById.get(e.fromNodeId);
            LayoutNode v = nodesById.get(e.toNodeId);
            return (u == null || v == null) ? 0 : Math.abs(u.layer - v.layer);
        }));
        var loopLaneY = new Object2FloatOpenHashMap<String>(loopEdges.size());
        for (int i = 0; i < loopEdges.size(); i++) {
            loopLaneY.put(loopEdges.get(i).id, maxRealBottom + loopLaneBasePad + i * loopLaneStepY);
        }

        MultiSourcePinPlan pinPlan = computeMultiSourcePins(
                edges,
                originKeysByInputPort,
                finalNodesById,
                allNodes,
                gutterNets,
                numGutters,
                opts,
                loopLaneY,
                maxRealBottom);
        Object2FloatMap<String> multiSourcePinY = pinPlan.pinYByEdgeId();
        List<MultiSourceJunction> junctions = pinPlan.junctions();

        // Build final TrunkSegment list using exact routed pin Ys and directional T1 teardrop orientations
        List<TrunkSegment> trunks = new ObjectArrayList<>();
        List<EdgeOriginColorScheme.GutterSpan> gutterSpans = new ObjectArrayList<>();
        for (int g = 0; g < numGutters; g++) {
            for (GutterNet net : gutterNets.get(g).values()) {
                if (net.laneIndex < 0) {
                    continue;
                }
                List<FloatPos> stubs = new ObjectArrayList<>();
                List<FloatPos> teeDots = new ObjectArrayList<>();
                List<TeePoint> tees = new ObjectArrayList<>();
                var leftYs = new IntOpenHashSet();
                var rightYs = new IntOpenHashSet();
                var allYs = new IntLinkedOpenHashSet();
                float actualMinY = Float.POSITIVE_INFINITY;
                float actualMaxY = Float.NEGATIVE_INFINITY;
                for (SegmentHop h : net.hops) {
                    float sy = absPortY(allNodes.get(h.fromId), h.fromPortId);
                    LayoutNode tn = allNodes.get(h.toId);
                    boolean finalMultiHop = tn != null && !tn.isDummy && !h.edge.hops.isEmpty() && h == h.edge.hops.get(h.edge.hops.size() - 1) && multiSourcePinY.containsKey(h.edge.id);
                    float ty = finalMultiHop ? multiSourcePinY.getFloat(h.edge.id) : absPortY(tn, h.toPortId);
                    actualMinY = Math.min(actualMinY, Math.min(sy, ty));
                    actualMaxY = Math.max(actualMaxY, Math.max(sy, ty));
                    int rsy = Math.round(sy * 2.0f);
                    int rty = Math.round(ty * 2.0f);
                    leftYs.add(rsy);
                    rightYs.add(rty);
                    allYs.add(rsy);
                    allYs.add(rty);
                }
                if (!Float.isFinite(actualMinY)) {
                    actualMinY = net.minY;
                    actualMaxY = net.maxY;
                }
                gutterSpans.add(new EdgeOriginColorScheme.GutterSpan(g, net.edge.fromNodeId, net.edge.fromPortId, actualMinY, actualMaxY));
                if (actualMaxY - actualMinY > 0.5f && allYs.size() >= 2) {
                    for (int ry : allYs) {
                        float y = ry * 0.5f;
                        boolean hasUp = y > actualMinY + 0.5f;
                        boolean hasDown = y < actualMaxY - 0.5f;
                        boolean hasLeft = leftYs.contains(ry);
                        boolean hasRight = rightYs.contains(ry);
                        if (hasUp && hasDown) {
                            float bdx = (hasLeft && hasRight) ? 0.0f : (hasLeft ? -1.0f : 1.0f);
                            teeDots.add(new FloatPos(net.laneX, y));
                            tees.add(new TeePoint(net.laneX, y, 0.0f, 1.0f, bdx, 0.0f));
                        } else if (hasLeft && hasRight) {
                            // Top 'T' or bottom 'inverted-T' where a horizontal branch crosses the vertical trunk end.
                            float bdy = hasDown ? 1.0f : -1.0f;
                            teeDots.add(new FloatPos(net.laneX, y));
                            tees.add(new TeePoint(net.laneX, y, 1.0f, 0.0f, 0.0f, bdy));
                        }
                    }
                }
                trunks.add(
                        new TrunkSegment(
                                net.key,
                                net.edge.fromPortId,
                                net.edge.fromNodeId,
                                net.edge.id,
                                g,
                                net.laneX,
                                actualMinY,
                                actualMaxY,
                                stubs,
                                teeDots,
                                tees));
            }
        }

        List<RoutedEdge> routedEdges = new ObjectArrayList<>(edges.size());
        Set<String> seenPrimaryPort = new ObjectOpenHashSet<>();
        int totalBends = 0;
        int straightCount = 0;
        for (MutableEdge e : edges) {
            int multiCount = originKeysByInputPort.getOrDefault(e.toPortId, List.of()).size();
            boolean multi = multiCount > 1;
            List<FloatPos> pts = new ObjectArrayList<>();
            if (e.loopBack) {
                NodePlacement u = finalNodesById.get(e.fromNodeId);
                NodePlacement v = finalNodesById.get(e.toNodeId);
                if (u == null || v == null) {
                    continue;
                }
                FactoryPortAnchor.PortAnchor pu = u.portsById().get(e.fromPortId);
                FactoryPortAnchor.PortAnchor pv = v.portsById().get(e.toPortId);
                if (pu == null || pv == null) {
                    continue;
                }
                float sx = u.x() + pu.relX();
                float sy = u.y() + pu.relY();
                float tx = v.x() + pv.relX();
                float ty = v.y() + pv.relY();
                float targetY = multi ? multiSourcePinY.getOrDefault(e.id, ty) : ty;
                float ly = loopLaneY.getOrDefault(e.id, maxRealBottom + loopLaneBasePad);
                appendPoint(pts, sx, sy);
                appendPoint(pts, sx + loopStubX, sy);
                appendPoint(pts, sx + loopStubX, ly);
                appendPoint(pts, tx - loopStubX, ly);
                appendPoint(pts, tx - loopStubX, targetY);
                appendPoint(pts, tx, targetY);
            } else {
                for (int hi = 0; hi < e.hops.size(); hi++) {
                    SegmentHop h = e.hops.get(hi);
                    LayoutNode fn = allNodes.get(h.fromId);
                    LayoutNode tn = allNodes.get(h.toId);
                    if (fn == null || tn == null) {
                        continue;
                    }
                    float sx = fn.isDummy ? fn.x : fn.x + fn.width;
                    float sy = absPortY(fn, h.fromPortId);
                    float tx = tn.isDummy ? tn.x : tn.x;
                    float ty = absPortY(tn, h.toPortId);
                    boolean finalMultiHop = multi && hi == e.hops.size() - 1 && !tn.isDummy;
                    float targetY = finalMultiHop ? multiSourcePinY.getOrDefault(e.id, ty) : ty;
                    appendPoint(pts, sx, sy);
                    String netKey = opts.bundleTrunks() ? e.fromPortId : e.id;
                    GutterNet net = (h.gutter >= 0 && h.gutter < numGutters) ? gutterNets.get(h.gutter).get(netKey) : null;
                    if (net != null && net.laneIndex >= 0 && Math.abs(sy - targetY) > 0.5f) {
                        appendPoint(pts, net.laneX, sy);
                        appendPoint(pts, net.laneX, targetY);
                    } else if (Math.abs(sy - targetY) > 0.5f) {
                        float mid = Math.min((sx + tx) * 0.5f, tx - 14.0f);
                        appendPoint(pts, mid, sy);
                        appendPoint(pts, mid, targetY);
                    }
                    appendPoint(pts, tx, targetY);
                }
            }
            pts = simplifyOrthogonal(pts);
            int bends = Math.max(0, pts.size() - 2);
            totalBends += bends;
            if (bends == 0 && !e.loopBack) {
                straightCount++;
            }
            boolean primary = seenPrimaryPort.add(e.fromPortId);
            float[] lbl = computeLabelAnchor(pts, e.loopBack, gutterX, numGutters);
            routedEdges.add(
                    new RoutedEdge(
                            e.id,
                            e.fromNodeId,
                            e.fromPortId,
                            e.toNodeId,
                            e.toPortId,
                            e.resource,
                            e.kind,
                            e.fromSourceCard,
                            e.byproduct,
                            e.loopBack,
                            e.ratePerSecond,
                            e.catalystPerMachine,
                            pts,
                            bends,
                            multi,
                            multi ? multiCount : 1,
                            primary,
                            lbl[0],
                            lbl[1]));
        }

        // Stage 8: Labels + collision avoidance
        List<EdgeLabel> rawLabels = new ObjectArrayList<>();
        var trunkTotalRates = new Object2DoubleOpenHashMap<String>();
        for (RoutedEdge e : routedEdges) {
            trunkTotalRates.addTo(e.fromPortId(), e.ratePerSecond());
        }
        var portFanOut = new Object2IntOpenHashMap<String>();
        for (RoutedEdge e : routedEdges) {
            portFanOut.addTo(e.fromPortId(), 1);
        }
        for (RoutedEdge e : routedEdges) {
            NodePlacement to = finalNodesById.get(e.toNodeId());
            boolean bottleneck = to != null && to.step() != null && to.step().bottleneck();
            boolean isTrunk = e.primaryLabelEdge();
            double displayRate = (isTrunk && opts.bundleTrunks() && portFanOut.getOrDefault(e.fromPortId(), 1) > 1) ? trunkTotalRates.getOrDefault(e.fromPortId(), e.ratePerSecond()) : e.ratePerSecond();
            rawLabels.add(
                    new EdgeLabel(
                            e.edgeId(),
                            e.fromPortId(),
                            e.fromNodeId(),
                            e.resource(),
                            displayRate,
                            e.catalystPerMachine(),
                            e.kind() == DagEdgeRoute.EdgeKind.catalyst,
                            isTrunk,
                            e.loopBack(),
                            bottleneck,
                            e.labelX(),
                            e.labelY()));
        }
        List<EdgeLabel> resolvedLabels = resolveLabelCollisions(rawLabels);

        // Compute crossings & overlaps
        CrossingStats crossingStats = computeCrossings(routedEdges, opts.bundleTrunks());
        int overlaps = countNodeOverlaps(finalNodes);

        // Source-origin coloring
        List<EdgeOriginColorScheme.ColorEdge> colorEdges = new ObjectArrayList<>(routedEdges.size());
        for (RoutedEdge e : routedEdges) {
            NodePlacement to = finalNodesById.get(e.toNodeId());
            double util = (to != null && to.step() != null) ? to.step().utilization() : 0.0;
            boolean bn = to != null && to.step() != null && to.step().bottleneck();
            colorEdges.add(
                    new EdgeOriginColorScheme.ColorEdge(
                            e.edgeId(),
                            e.fromNodeId(),
                            e.fromPortId(),
                            e.toNodeId(),
                            e.kind(),
                            e.fromSourceCard(),
                            e.byproduct(),
                            e.loopBack(),
                            util,
                            bn));
        }
        EdgeOriginColorScheme.Assignment coloring = EdgeOriginColorScheme.compute(
                opts.colorMode(),
                colorEdges,
                gutterSpans,
                crossingStats.crossingPairs,
                labelsMap,
                previousStickySlots,
                pal);

        // Compute bounds
        float minBx = Float.POSITIVE_INFINITY;
        float minBy = Float.POSITIVE_INFINITY;
        float maxBx = Float.NEGATIVE_INFINITY;
        float maxBy = Float.NEGATIVE_INFINITY;
        for (NodePlacement np : finalNodes) {
            minBx = Math.min(minBx, np.x());
            minBy = Math.min(minBy, np.y());
            maxBx = Math.max(maxBx, np.maxX());
            maxBy = Math.max(maxBy, np.maxY());
        }
        for (RoutedEdge e : routedEdges) {
            for (FloatPos p : e.points()) {
                minBx = Math.min(minBx, (float) p.x());
                minBy = Math.min(minBy, (float) p.y());
                maxBx = Math.max(maxBx, (float) p.x());
                maxBy = Math.max(maxBy, (float) p.y());
            }
        }
        if (!Float.isFinite(minBx)) {
            minBx = 0;
            minBy = 0;
            maxBx = 0;
            maxBy = 0;
        }
        float pad = 16.0f;
        double straightRatio = routedEdges.isEmpty() ? 1.0 : (double) straightCount / routedEdges.size();
        QualityMetrics metrics = new QualityMetrics(
                machineNodes.size(),
                sourceNodes.size(),
                routedEdges.size(),
                straightRatio,
                crossingStats.visualCrossings,
                crossingStats.rawCrossings,
                totalBends,
                maxLanes,
                coloring.adjacentColorClashes(),
                overlaps);

        return new LayoutResult(
                snapshot,
                opts,
                Collections.unmodifiableList(finalNodes),
                Collections.unmodifiableMap(finalNodesById),
                Collections.unmodifiableList(routedEdges),
                Collections.unmodifiableList(trunks),
                Collections.unmodifiableList(junctions),
                Collections.unmodifiableList(resolvedLabels),
                coloring,
                metrics,
                minBx - pad,
                minBy - pad,
                maxBx + pad,
                maxBy + pad);
    }

    // region cluster building

    private static List<MutableCluster> buildInputClusters(
                                                           FactoryPlanSnapshot.FactoryStep step,
                                                           Map<String, List<RawLink>> incomingByPortKey,
                                                           Set<String> inlinedSources,
                                                           Map<String, FactoryPlanSnapshot.SourceKind> sourceKinds,
                                                           List<RawLink> allRawLinks) {
        Map<Namespace, MutableCluster> byGroup = new Object2ObjectLinkedOpenHashMap<>();
        for (var e : step.inputRatesPerSecond().object2DoubleEntrySet()) {
            if (e.getDoubleValue() <= 1e-12) {
                continue;
            }
            StackKey res = e.getKey();
            PresentationGroup grp = FactoryPortAnchor.resolveGroup(res, true, false);
            FactoryPortAnchor.PortShape shape = FactoryPortAnchor.shapeFor(grp, res, false);
            FactoryPlanSnapshot.SourceKind inlineKind = findInlinedSourceKind(step.stepId(), res, false, inlinedSources, sourceKinds, allRawLinks);
            String pk = step.stepId() + "|" + res.canonicalKey() + "|false";
            List<RawLink> links = incomingByPortKey.getOrDefault(pk, List.of());
            FactoryPortAnchor.PortAnchor anchor = new FactoryPortAnchor.PortAnchor(
                    FactoryPortAnchor.portId(step.stepId(), true, res),
                    step.stepId(),
                    res,
                    true,
                    false,
                    false,
                    false,
                    1.0f,
                    e.getDoubleValue(),
                    0L,
                    grp.id(),
                    grp.sortOrder(),
                    shape,
                    0.0f,
                    0.0f,
                    !links.isEmpty(),
                    links.size() > 1,
                    false,
                    false,
                    null,
                    inlineKind,
                    List.of());
            byGroup.computeIfAbsent(grp.id(), ignored -> new MutableCluster(grp, true)).ports.add(anchor);
        }
        for (FactoryPlanSnapshot.CatalystRequirement cat : step.catalysts()) {
            if (cat.perMachine() <= 0L) {
                continue;
            }
            StackKey res = cat.resource();
            PresentationGroup grp = FactoryPortAnchor.resolveGroup(res, true, true);
            FactoryPlanSnapshot.SourceKind inlineKind = findInlinedSourceKind(step.stepId(), res, true, inlinedSources, sourceKinds, allRawLinks);
            String pk = step.stepId() + "|" + res.canonicalKey() + "|true";
            List<RawLink> links = incomingByPortKey.getOrDefault(pk, List.of());
            FactoryPortAnchor.PortAnchor anchor = new FactoryPortAnchor.PortAnchor(
                    FactoryPortAnchor.portId(step.stepId(), true, res) + ":cat",
                    step.stepId(),
                    res,
                    true,
                    true,
                    false,
                    false,
                    1.0f,
                    0.0,
                    cat.perMachine(),
                    grp.id(),
                    grp.sortOrder(),
                    FactoryPortAnchor.PortShape.diamond,
                    0.0f,
                    0.0f,
                    !links.isEmpty(),
                    links.size() > 1,
                    false,
                    false,
                    null,
                    inlineKind,
                    List.of());
            byGroup.computeIfAbsent(grp.id(), ignored -> new MutableCluster(grp, true)).ports.add(anchor);
        }
        List<MutableCluster> list = new ObjectArrayList<>(byGroup.values());
        list.sort(Comparator.comparingInt((MutableCluster c) -> c.group.sortOrder()).thenComparing(c -> c.group.id().toString()));
        return list;
    }

    private static List<MutableCluster> buildOutputClusters(
                                                            FactoryPlanSnapshot.FactoryStep step,
                                                            FactoryPlanSnapshot snapshot,
                                                            Map<String, FactoryPlanSnapshot.FactoryByproduct> byproductMap,
                                                            Set<String> consumedOutputs) {
        Map<Namespace, MutableCluster> byGroup = new Object2ObjectLinkedOpenHashMap<>();
        StackKey firstTarget = null;
        StackKey firstAny = null;
        for (StackKey res : step.outputRatesPerSecond().keySet()) {
            if (firstAny == null) {
                firstAny = res;
            }
            if (firstTarget == null && snapshot.targetOutputRatesPerSecond().containsKey(res)) {
                firstTarget = res;
            }
        }
        StackKey primary = firstTarget != null ? firstTarget : firstAny;
        for (var e : step.outputRatesPerSecond().object2DoubleEntrySet()) {
            if (e.getDoubleValue() <= 1e-12) {
                continue;
            }
            StackKey res = e.getKey();
            PresentationGroup grp = FactoryPortAnchor.resolveGroup(res, false, false);
            FactoryPortAnchor.PortShape shape = FactoryPortAnchor.shapeFor(grp, res, false);
            FactoryPlanSnapshot.FactoryByproduct bp = byproductMap.get(step.stepId() + "|" + res.canonicalKey());
            boolean isPrimary = res.equals(primary);
            boolean isTarget = snapshot.targetOutputRatesPerSecond().getOrDefault(res, 0.0) > 1e-12;
            boolean isByproduct = bp != null || (!isPrimary && step.outputRatesPerSecond().size() > 1);
            ByproductPolicy policy = bp != null ? bp.policy() : null;
            boolean inlineSink = isTarget || (bp != null && bp.ratePerSecond() > 1e-12);
            float chance = step.outputChances().getOrDefault(res, 1.0f);
            FactoryPortAnchor.PortAnchor anchor = new FactoryPortAnchor.PortAnchor(
                    FactoryPortAnchor.portId(step.stepId(), false, res),
                    step.stepId(),
                    res,
                    false,
                    false,
                    isByproduct,
                    isPrimary,
                    chance,
                    e.getDoubleValue(),
                    0L,
                    grp.id(),
                    grp.sortOrder(),
                    shape,
                    cardWidth,
                    0.0f,
                    false,
                    false,
                    inlineSink,
                    isTarget,
                    policy,
                    null,
                    List.of());
            byGroup.computeIfAbsent(grp.id(), ignored -> new MutableCluster(grp, false)).ports.add(anchor);
        }
        for (MutableCluster c : byGroup.values()) {
            c.ports.sort(
                    Comparator
                            .comparing((FactoryPortAnchor.PortAnchor p) -> !p.primaryOutput())
                            .thenComparing(p -> !consumedOutputs.contains(step.stepId() + "|" + p.resource().canonicalKey()))
                            .thenComparing(p -> p.resource().canonicalKey()));
        }
        List<MutableCluster> list = new ObjectArrayList<>(byGroup.values());
        list.sort(Comparator.comparingInt((MutableCluster c) -> c.group.sortOrder()).thenComparing(c -> c.group.id().toString()));
        return list;
    }

    private static FactoryPlanSnapshot.@Nullable SourceKind findInlinedSourceKind(
                                                                                  String stepId,
                                                                                  StackKey res,
                                                                                  boolean catalyst,
                                                                                  Set<String> inlinedSources,
                                                                                  Map<String, FactoryPlanSnapshot.SourceKind> sourceKinds,
                                                                                  List<RawLink> rawLinks) {
        for (RawLink rl : rawLinks) {
            if (rl.fromSourceCard && rl.toNodeId.equals(stepId) && rl.resource.equals(res) && rl.catalyst == catalyst && inlinedSources.contains(rl.fromNodeId)) {
                return sourceKinds.getOrDefault(rl.fromNodeId, FactoryPlanSnapshot.SourceKind.rawWorld);
            }
        }
        return null;
    }

    private static @Nullable String findOrCreatePortId(LayoutNode node, boolean input, StackKey res, boolean catalyst) {
        String id = FactoryPortAnchor.portId(node.id, input, res) + (catalyst ? ":cat" : "");
        if (node.portRelY.containsKey(id)) {
            return id;
        }
        return null;
    }

    private static @Nullable String findSingleProducer(List<FactoryPlanSnapshot.FactoryStep> steps, StackKey res, String excludeId) {
        String found = null;
        for (FactoryPlanSnapshot.FactoryStep s : steps) {
            if (s.stepId().equals(excludeId)) {
                continue;
            }
            if (s.outputRatesPerSecond().getOrDefault(res, 0.0) > 1e-12) {
                if (found != null) {
                    return null;
                }
                found = s.stepId();
            }
        }
        return found;
    }

    // endregion

    // region SCC & layering

    private static void markSccAndLoopBacks(
                                            List<LayoutNode> machines,
                                            List<LayoutNode> sources,
                                            List<MutableEdge> edges,
                                            FactoryPlanSnapshot snapshot) {
        Map<String, List<MutableEdge>> adj = new Object2ObjectOpenHashMap<>();
        for (LayoutNode m : machines) {
            adj.put(m.id, new ObjectArrayList<>());
        }
        for (MutableEdge e : edges) {
            if (e.fromSourceCard) {
                continue;
            }
            if (e.fromNodeId.equals(e.toNodeId)) {
                e.loopBack = true;
                if (e.kind == DagEdgeRoute.EdgeKind.material) {
                    e.kind = DagEdgeRoute.EdgeKind.loopBack;
                }
                continue;
            }
            List<MutableEdge> list = adj.get(e.fromNodeId);
            if (list != null && adj.containsKey(e.toNodeId)) {
                list.add(e);
            }
        }
        // Tarjan SCC
        var index = new Object2IntOpenHashMap<String>(machines.size());
        var lowlink = new Object2IntOpenHashMap<String>(machines.size());
        Set<String> onStack = new ObjectOpenHashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        var sccId = new Object2IntOpenHashMap<String>(machines.size());
        sccId.defaultReturnValue(-1);
        var sccSize = new Int2IntOpenHashMap();
        int[] counter = { 0, 0 };
        for (LayoutNode m : machines) {
            if (!index.containsKey(m.id)) {
                tarjan(m.id, adj, index, lowlink, onStack, stack, sccId, sccSize, counter);
            }
        }

        // Identify target-producing machine steps so cycle cuts never invert the target into the left side.
        Set<String> targetNodeIds = collectTargetNodeIds(machines, snapshot);
        Map<String, Integer> distFromSources = computeSourceDistances(machines, sources, edges, targetNodeIds);

        // Group machines by SCC and run weighted Eades-Lin-Smyth Greedy FAS inside every multi-node SCC.
        var membersByScc = new Int2ObjectLinkedOpenHashMap<List<LayoutNode>>();
        for (LayoutNode m : machines) {
            int cid = sccId.getInt(m.id);
            if (cid >= 0) {
                membersByScc.computeIfAbsent(cid, ignored -> new ObjectArrayList<>(2)).add(m);
            }
        }
        for (var entry : membersByScc.int2ObjectEntrySet()) {
            List<LayoutNode> members = entry.getValue();
            if (members.size() <= 1) {
                continue;
            }
            breakSccCyclesGreedyFas(entry.getIntKey(), members, edges, sccId, targetNodeIds, distFromSources);
        }

        // Defensive acyclicity guarantee ordered from upstream sources toward targets.
        List<LayoutNode> orderedMachines = new ObjectArrayList<>(machines);
        orderedMachines.sort(
                Comparator.comparingInt((LayoutNode m) -> targetNodeIds.contains(m.id) ? 1 : 0)
                        .thenComparingInt(m -> distFromSources.getOrDefault(m.id, Integer.MAX_VALUE))
                        .thenComparing(m -> m.id));
        var color = new Object2IntOpenHashMap<String>(machines.size());
        for (LayoutNode m : orderedMachines) {
            if (color.getOrDefault(m.id, 0) == 0) {
                breakCyclesDfs(m.id, adj, color);
            }
        }
        // Collect resources actually circulating inside each multi-node SCC (including loopBack edges)
        // so unrelated one-way ingredients entering/leaving an SCC machine stay clean EdgeKind.material.
        var sccCycledResources = new Int2ObjectOpenHashMap<Set<StackKey>>();
        for (MutableEdge e : edges) {
            if (e.fromSourceCard) {
                continue;
            }
            int su = sccId.getInt(e.fromNodeId);
            int sv = sccId.getInt(e.toNodeId);
            if (su >= 0 && su == sv && sccSize.getOrDefault(su, 0) > 1) {
                sccCycledResources.computeIfAbsent(su, ignored -> new ObjectOpenHashSet<>()).add(e.resource);
            }
        }
        // Tag cycleFeed / cycleTransfer / cycleOutput only for resources that actually participate in the SCC
        for (MutableEdge e : edges) {
            if (e.loopBack || e.kind == DagEdgeRoute.EdgeKind.catalyst || e.kind == DagEdgeRoute.EdgeKind.autoLine) {
                continue;
            }
            int su = sccId.getInt(e.fromNodeId);
            int sv = sccId.getInt(e.toNodeId);
            int sizeU = sccSize.get(su);
            int sizeV = sccSize.get(sv);
            if (su >= 0 && su == sv && sizeU > 1) {
                e.kind = DagEdgeRoute.EdgeKind.cycleTransfer;
            } else if (sizeV > 1 && sizeU <= 1 && sccCycledResources.getOrDefault(sv, Set.of()).contains(e.resource)) {
                e.kind = DagEdgeRoute.EdgeKind.cycleFeed;
            } else if (sizeU > 1 && sizeV <= 1 && sccCycledResources.getOrDefault(su, Set.of()).contains(e.resource)) {
                e.kind = DagEdgeRoute.EdgeKind.cycleOutput;
            }
        }
        // Homogeneity invariant: forward branches leaving the same output port share a trunk and T-junction,
        // so they must never switch cable jacket/color mid-fork. Unify mixed forward kinds to material.
        Map<String, List<MutableEdge>> forwardByPort = new Object2ObjectOpenHashMap<>();
        for (MutableEdge e : edges) {
            if (e.loopBack || e.kind == DagEdgeRoute.EdgeKind.catalyst || e.kind == DagEdgeRoute.EdgeKind.autoLine) {
                continue;
            }
            forwardByPort.computeIfAbsent(e.fromPortId, ignored -> new ObjectArrayList<>(2)).add(e);
        }
        for (List<MutableEdge> portEdges : forwardByPort.values()) {
            if (portEdges.size() < 2) {
                continue;
            }
            DagEdgeRoute.EdgeKind firstKind = portEdges.getFirst().kind;
            boolean mixed = false;
            for (int i = 1; i < portEdges.size(); i++) {
                if (portEdges.get(i).kind != firstKind) {
                    mixed = true;
                    break;
                }
            }
            if (mixed) {
                for (MutableEdge pe : portEdges) {
                    pe.kind = DagEdgeRoute.EdgeKind.material;
                }
            }
        }
    }

    private static Set<String> collectTargetNodeIds(List<LayoutNode> machines, FactoryPlanSnapshot snapshot) {
        Set<String> targetNodeIds = new ObjectOpenHashSet<>();
        if (snapshot.targetOutputRatesPerSecond().isEmpty()) {
            return targetNodeIds;
        }
        for (LayoutNode m : machines) {
            if (m.step == null) {
                continue;
            }
            for (StackKey out : m.step.outputRatesPerSecond().keySet()) {
                if (snapshot.targetOutputRatesPerSecond().containsKey(out)) {
                    targetNodeIds.add(m.id);
                    break;
                }
            }
        }
        return targetNodeIds;
    }

    private static Map<String, Integer> computeSourceDistances(
                                                               List<LayoutNode> machines,
                                                               List<LayoutNode> sources,
                                                               List<MutableEdge> edges,
                                                               Set<String> targetNodeIds) {
        Map<String, List<MutableEdge>> outAll = new Object2ObjectOpenHashMap<>();
        Set<String> hasMachineIncoming = new ObjectOpenHashSet<>();
        for (LayoutNode m : machines) {
            outAll.put(m.id, new ObjectArrayList<>());
        }
        for (LayoutNode s : sources) {
            outAll.put(s.id, new ObjectArrayList<>());
        }
        for (MutableEdge e : edges) {
            if (e.loopBack || e.fromNodeId.equals(e.toNodeId)) {
                continue;
            }
            List<MutableEdge> ol = outAll.get(e.fromNodeId);
            if (ol != null) {
                ol.add(e);
            }
            if (!e.fromSourceCard) {
                hasMachineIncoming.add(e.toNodeId);
            }
        }
        // The second traversal seeds its queue from this exact key order.
        Map<String, Integer> dist = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        for (LayoutNode s : sources) {
            dist.put(s.id, 0);
            queue.add(s.id);
        }
        for (LayoutNode m : machines) {
            if (!hasMachineIncoming.contains(m.id) && !dist.containsKey(m.id)) {
                dist.put(m.id, 1);
                queue.add(m.id);
            }
        }
        // Phase 1: primary forward chemical paths (avoid byproduct & target-exit edges).
        while (!queue.isEmpty()) {
            String u = queue.poll();
            int du = dist.getOrDefault(u, 0);
            for (MutableEdge e : outAll.getOrDefault(u, List.of())) {
                if (e.byproduct) {
                    continue;
                }
                if (targetNodeIds.contains(u) && !targetNodeIds.contains(e.toNodeId)) {
                    continue;
                }
                if (!dist.containsKey(e.toNodeId)) {
                    dist.put(e.toNodeId, du + 1);
                    queue.add(e.toNodeId);
                }
            }
        }
        // Phase 2: relax any remaining nodes reachable only via byproduct/cyclic edges.
        queue.addAll(dist.keySet());
        while (!queue.isEmpty()) {
            String u = queue.poll();
            int du = dist.getOrDefault(u, 0);
            for (MutableEdge e : outAll.getOrDefault(u, List.of())) {
                if (!dist.containsKey(e.toNodeId)) {
                    dist.put(e.toNodeId, du + 1);
                    queue.add(e.toNodeId);
                }
            }
        }
        return dist;
    }

    private static void breakSccCyclesGreedyFas(
                                                int cid,
                                                List<LayoutNode> members,
                                                List<MutableEdge> allEdges,
                                                Object2IntMap<String> sccId,
                                                Set<String> targetNodeIds,
                                                Map<String, Integer> distFromSources) {
        Set<String> memberIds = new ObjectOpenHashSet<>(members.size() * 2);
        for (LayoutNode m : members) {
            memberIds.add(m.id);
        }
        Set<String> extIn = new ObjectOpenHashSet<>();
        Set<String> extOut = new ObjectOpenHashSet<>();
        for (String id : memberIds) {
            if (targetNodeIds.contains(id)) {
                extOut.add(id);
            }
        }
        List<MutableEdge> intraEdges = new ObjectArrayList<>();
        Map<String, List<MutableEdge>> intraOut = new Object2ObjectOpenHashMap<>(members.size() * 2);
        Map<String, List<MutableEdge>> intraIn = new Object2ObjectOpenHashMap<>(members.size() * 2);
        for (String id : memberIds) {
            intraOut.put(id, new ObjectArrayList<>());
            intraIn.put(id, new ObjectArrayList<>());
        }
        for (MutableEdge e : allEdges) {
            if (e.loopBack) {
                continue;
            }
            boolean uIn = !e.fromSourceCard && memberIds.contains(e.fromNodeId);
            boolean vIn = memberIds.contains(e.toNodeId);
            if (uIn && vIn) {
                if (e.fromNodeId.equals(e.toNodeId)) {
                    continue;
                }
                // Any intra-SCC edge leaving a final target machine back into a non-target machine
                // is inherently a recycle return; cutting it first guarantees targets sit rightmost
                // and lets the remaining synthesis chain peel cleanly left-to-right.
                if (targetNodeIds.contains(e.fromNodeId) && !targetNodeIds.contains(e.toNodeId)) {
                    e.loopBack = true;
                    if (e.kind == DagEdgeRoute.EdgeKind.material) {
                        e.kind = DagEdgeRoute.EdgeKind.loopBack;
                    }
                    continue;
                }
                intraEdges.add(e);
                Objects.requireNonNull(intraOut.get(e.fromNodeId)).add(e);
                Objects.requireNonNull(intraIn.get(e.toNodeId)).add(e);
            } else if (!uIn && vIn) {
                extIn.add(e.toNodeId);
            } else if (uIn) {
                int sv = sccId.getInt(e.toNodeId);
                if (sv != cid) {
                    extOut.add(e.fromNodeId);
                }
            }
        }
        if (intraEdges.isEmpty()) {
            return;
        }

        // Target- and byproduct-weighted Eades-Lin-Smyth Greedy Feedback Arc Set:
        // keeps primary chemical synthesis steps strictly left-to-right and prefers cutting
        // target-exit or byproduct recycle edges as minimal loopBacks.
        Set<String> active = new ObjectLinkedOpenHashSet<>(memberIds);
        List<String> leftOrder = new ObjectArrayList<>(members.size());
        List<String> rightOrder = new ObjectArrayList<>(members.size());

        Comparator<String> sinkOrder = Comparator
                .comparingInt((String id) -> targetNodeIds.contains(id) ? 0 : 1)
                .thenComparingInt(id -> extOut.contains(id) ? 0 : 1)
                .thenComparing(
                        (a, b) -> Integer.compare(
                                distFromSources.getOrDefault(b, -1),
                                distFromSources.getOrDefault(a, -1)))
                .thenComparing(Comparator.reverseOrder());
        Comparator<String> sourceOrder = Comparator
                .comparingInt((String id) -> targetNodeIds.contains(id) ? 1 : 0)
                .thenComparingInt(id -> extIn.contains(id) ? 0 : 1)
                .thenComparingInt(id -> distFromSources.getOrDefault(id, Integer.MAX_VALUE))
                .thenComparing(Comparator.naturalOrder());

        while (!active.isEmpty()) {
            // 1. Peel all active intra-SCC sinks onto rightOrder (reversed at the end).
            boolean peeledSink;
            do {
                peeledSink = false;
                List<String> sinks = new ObjectArrayList<>();
                for (String u : active) {
                    boolean hasActiveOut = false;
                    for (MutableEdge e : intraOut.getOrDefault(u, List.of())) {
                        if (active.contains(e.toNodeId)) {
                            hasActiveOut = true;
                            break;
                        }
                    }
                    if (!hasActiveOut) {
                        sinks.add(u);
                    }
                }
                if (!sinks.isEmpty()) {
                    sinks.sort(sinkOrder);
                    for (String s : sinks) {
                        active.remove(s);
                        rightOrder.add(s);
                    }
                    peeledSink = true;
                }
            } while (peeledSink && !active.isEmpty());

            // 2. Peel all active intra-SCC sources onto leftOrder.
            boolean peeledSource;
            do {
                peeledSource = false;
                List<String> srcs = new ObjectArrayList<>();
                for (String u : active) {
                    boolean hasActiveIn = false;
                    for (MutableEdge e : intraIn.getOrDefault(u, List.of())) {
                        if (active.contains(e.fromNodeId)) {
                            hasActiveIn = true;
                            break;
                        }
                    }
                    if (!hasActiveIn) {
                        srcs.add(u);
                    }
                }
                if (!srcs.isEmpty()) {
                    srcs.sort(sourceOrder);
                    for (String s : srcs) {
                        active.remove(s);
                        leftOrder.add(s);
                    }
                    peeledSource = true;
                }
            } while (peeledSource && !active.isEmpty());

            if (active.isEmpty()) {
                break;
            }

            // 3. Cycle core knot: pick pivot maximizing anchored weighted (outW - inW) to place on leftOrder.
            String bestNode = null;
            double bestScore = Double.NEGATIVE_INFINITY;
            int bestDist = Integer.MAX_VALUE;
            for (String u : active) {
                double outW = 0.0;
                for (MutableEdge e : intraOut.getOrDefault(u, List.of())) {
                    if (active.contains(e.toNodeId)) {
                        outW += forwardEdgeKeepWeight(e, targetNodeIds);
                    }
                }
                double inW = 0.0;
                for (MutableEdge e : intraIn.getOrDefault(u, List.of())) {
                    if (active.contains(e.fromNodeId)) {
                        inW += forwardEdgeKeepWeight(e, targetNodeIds);
                    }
                }
                double score = (outW - inW) + (extIn.contains(u) ? 1.5 : 0.0) - (extOut.contains(u) ? 1.5 : 0.0) - (targetNodeIds.contains(u) ? 100.0 : 0.0);
                int d = distFromSources.getOrDefault(u, Integer.MAX_VALUE);
                if (bestNode == null || score > bestScore + 1e-9 || (Math.abs(score - bestScore) <= 1e-9 && (d < bestDist || (d == bestDist && u.compareTo(bestNode) < 0)))) {
                    bestNode = u;
                    bestScore = score;
                    bestDist = d;
                }
            }
            if (bestNode != null) {
                active.remove(bestNode);
                leftOrder.add(bestNode);
            }
        }

        Collections.reverse(rightOrder);
        var pos = new Object2IntOpenHashMap<String>(members.size());
        int idx = 0;
        for (String u : leftOrder) {
            pos.put(u, idx++);
        }
        for (String u : rightOrder) {
            pos.put(u, idx++);
        }
        for (MutableEdge e : intraEdges) {
            int pu = pos.getOrDefault(e.fromNodeId, 0);
            int pv = pos.getOrDefault(e.toNodeId, 0);
            if (pu >= pv) {
                e.loopBack = true;
                if (e.kind == DagEdgeRoute.EdgeKind.material) {
                    e.kind = DagEdgeRoute.EdgeKind.loopBack;
                }
            }
        }
    }

    private static double forwardEdgeKeepWeight(MutableEdge e, Set<String> targetNodeIds) {
        if (targetNodeIds.contains(e.fromNodeId) && !targetNodeIds.contains(e.toNodeId)) {
            return 0.05;
        }
        if (e.byproduct) {
            return 0.25;
        }
        return 1.0;
    }

    private static void tarjan(
                               String v,
                               Map<String, List<MutableEdge>> adj,
                               Object2IntMap<String> index,
                               Object2IntMap<String> lowlink,
                               Set<String> onStack,
                               Deque<String> stack,
                               Object2IntMap<String> sccId,
                               Int2IntMap sccSize,
                               int[] counter) {
        int idx = counter[0]++;
        index.put(v, idx);
        lowlink.put(v, idx);
        stack.push(v);
        onStack.add(v);
        for (MutableEdge e : adj.getOrDefault(v, List.of())) {
            String w = e.toNodeId;
            if (!index.containsKey(w)) {
                tarjan(w, adj, index, lowlink, onStack, stack, sccId, sccSize, counter);
                lowlink.put(v, Math.min(lowlink.getOrDefault(v, idx), lowlink.getOrDefault(w, idx)));
            } else if (onStack.contains(w)) {
                lowlink.put(v, Math.min(lowlink.getOrDefault(v, idx), index.getOrDefault(w, idx)));
            }
        }
        if (lowlink.getInt(v) == index.getInt(v)) {
            int cid = counter[1]++;
            int size = 0;
            while (!stack.isEmpty()) {
                String w = stack.pop();
                onStack.remove(w);
                sccId.put(w, cid);
                size++;
                if (w.equals(v)) {
                    break;
                }
            }
            sccSize.put(cid, size);
        }
    }

    private static void breakCyclesDfs(String u, Map<String, List<MutableEdge>> adj, Object2IntMap<String> color) {
        color.put(u, 1);
        for (MutableEdge e : adj.getOrDefault(u, List.of())) {
            if (e.loopBack) {
                continue;
            }
            int c = color.getOrDefault(e.toNodeId, 0);
            if (c == 1) {
                e.loopBack = true;
                if (e.kind == DagEdgeRoute.EdgeKind.material) {
                    e.kind = DagEdgeRoute.EdgeKind.loopBack;
                }
            } else if (c == 0) {
                breakCyclesDfs(e.toNodeId, adj, color);
            }
        }
        color.put(u, 2);
    }

    private static int assignLayers(
                                    List<LayoutNode> machines,
                                    List<LayoutNode> sources,
                                    List<MutableEdge> edges,
                                    FactoryPlanSnapshot snapshot) {
        Map<String, List<String>> succ = new Object2ObjectOpenHashMap<>();
        Map<String, List<String>> pred = new Object2ObjectOpenHashMap<>();
        Map<String, LayoutNode> byId = new Object2ObjectOpenHashMap<>();
        for (LayoutNode m : machines) {
            succ.put(m.id, new ObjectArrayList<>());
            pred.put(m.id, new ObjectArrayList<>());
            byId.put(m.id, m);
        }
        for (MutableEdge e : edges) {
            if (e.loopBack || e.fromSourceCard) {
                continue;
            }
            List<String> sl = succ.get(e.fromNodeId);
            List<String> pl = pred.get(e.toNodeId);
            if (sl != null && pl != null) {
                sl.add(e.toNodeId);
                pl.add(e.fromNodeId);
            }
        }
        // Initialize from strictly monotonic ASAP layers (longest path from zero-in-degree machines),
        // pinning target sinks to maxDist so every forward edge satisfies layer[p] < layer[u] from step 0.
        var asapMemo = new Object2IntOpenHashMap<String>(machines.size());
        int maxDist = 0;
        for (LayoutNode m : machines) {
            int d = longestToSink(m.id, pred, asapMemo, new ObjectOpenHashSet<>());
            maxDist = Math.max(maxDist, d);
        }
        Set<String> targetNodeIds = collectTargetNodeIds(machines, snapshot);
        for (LayoutNode m : machines) {
            int a = asapMemo.getOrDefault(m.id, 0);
            boolean isSink = succ.getOrDefault(m.id, List.of()).isEmpty();
            m.layer = (isSink && targetNodeIds.contains(m.id)) ? maxDist : a;
        }
        // Min-total-edge-span relaxation (Gansner et al. 1993): preserves layer[p] < layer[m] < layer[s]
        // as a strict invariant while snugging raw-fed machines next to consumers and pulling multi-input
        // fan-in intermediates left to cut skip edges.
        List<LayoutNode> relaxOrder = new ObjectArrayList<>(machines);
        for (int pass = 0; pass < 8; pass++) {
            boolean reverse = (pass % 2 == 0);
            relaxOrder.sort(
                    reverse ? Comparator.comparingInt((LayoutNode m) -> -m.layer).thenComparing(m -> m.id) : Comparator.comparingInt((LayoutNode m) -> m.layer).thenComparing(m -> m.id));
            boolean moved = false;
            for (LayoutNode m : relaxOrder) {
                if (targetNodeIds.contains(m.id)) {
                    continue;
                }
                List<String> ps = pred.getOrDefault(m.id, List.of());
                List<String> ss = succ.getOrDefault(m.id, List.of());
                if (ss.isEmpty()) {
                    continue;
                }
                int lo = 0;
                for (String p : ps) {
                    LayoutNode pn = byId.get(p);
                    if (pn != null) {
                        lo = Math.max(lo, pn.layer + 1);
                    }
                }
                int hi = maxDist;
                for (String s : ss) {
                    LayoutNode sn = byId.get(s);
                    if (sn != null) {
                        hi = Math.min(hi, sn.layer - 1);
                    }
                }
                if (lo < hi) {
                    int desired = m.layer;
                    if (ps.size() > ss.size()) {
                        desired = lo;
                    } else if (ss.size() > ps.size() || ps.isEmpty()) {
                        desired = hi;
                    } else if (reverse) {
                        desired = hi;
                    }
                    if (desired != m.layer) {
                        m.layer = desired;
                        moved = true;
                    }
                }
            }
            if (!moved) {
                break;
            }
        }
        // Source cards: min(succ layer) - 1
        var minSuccLayer = new Object2IntOpenHashMap<String>(sources.size());
        for (MutableEdge e : edges) {
            if (e.fromSourceCard) {
                LayoutNode to = byId.get(e.toNodeId);
                if (to != null) {
                    minSuccLayer.mergeInt(e.fromNodeId, to.layer, (int a, int b) -> Math.min(a, b));
                }
            }
        }
        for (LayoutNode s : sources) {
            s.layer = minSuccLayer.getOrDefault(s.id, 1) - 1;
        }
        int minLayer = 0;
        for (LayoutNode m : machines) {
            minLayer = Math.min(minLayer, m.layer);
        }
        for (LayoutNode s : sources) {
            minLayer = Math.min(minLayer, s.layer);
        }
        int maxLayer = 0;
        for (LayoutNode m : machines) {
            m.layer -= minLayer;
            maxLayer = Math.max(maxLayer, m.layer);
        }
        for (LayoutNode s : sources) {
            s.layer -= minLayer;
            maxLayer = Math.max(maxLayer, s.layer);
        }
        return maxLayer + 1;
    }

    private static int longestToSink(
                                     String u,
                                     Map<String, List<String>> succ,
                                     Object2IntMap<String> memo,
                                     Set<String> visiting) {
        int cached = memo.getOrDefault(u, -1);
        if (cached >= 0) {
            return cached;
        }
        if (!visiting.add(u)) {
            return 0;
        }
        int best = 0;
        for (String v : succ.getOrDefault(u, List.of())) {
            best = Math.max(best, 1 + longestToSink(v, succ, memo, visiting));
        }
        visiting.remove(u);
        memo.put(u, best);
        return best;
    }

    // endregion

    // region crossing reduction & PAV Y

    private static void stackColumnInitial(List<LayoutNode> col) {
        float y = 0.0f;
        for (int i = 0; i < col.size(); i++) {
            LayoutNode n = col.get(i);
            n.y = y;
            n.orderInLayer = i;
            y += n.height + (n.isDummy ? dummyGapY : (n.isSource ? sourceGapY : machineGapY));
        }
    }

    private static void orderColumn(
                                    List<LayoutNode> col,
                                    boolean useIncoming,
                                    Map<String, LayoutNode> allNodes,
                                    Map<String, List<SegmentHop>> inHops,
                                    Map<String, List<SegmentHop>> outHops) {
        if (col.size() <= 1) {
            return;
        }
        var bary = new Object2DoubleOpenHashMap<String>(col.size());
        for (int i = 0; i < col.size(); i++) {
            LayoutNode n = col.get(i);
            double sum = 0.0;
            int count = 0;
            List<SegmentHop> primary = useIncoming ? inHops.getOrDefault(n.id, List.of()) : outHops.getOrDefault(n.id, List.of());
            for (SegmentHop h : primary) {
                String otherId = useIncoming ? h.fromId : h.toId;
                String otherPort = useIncoming ? h.fromPortId : h.toPortId;
                LayoutNode other = allNodes.get(otherId);
                if (other != null) {
                    sum += absPortY(other, otherPort);
                    count++;
                }
            }
            if (count == 0 && n.isSource) {
                // Fallback to opposite side so degree-1 source cards never sink to the bottom
                List<SegmentHop> fallback = useIncoming ? outHops.getOrDefault(n.id, List.of()) : inHops.getOrDefault(n.id, List.of());
                for (SegmentHop h : fallback) {
                    String otherId = useIncoming ? h.toId : h.fromId;
                    String otherPort = useIncoming ? h.toPortId : h.fromPortId;
                    LayoutNode other = allNodes.get(otherId);
                    if (other != null) {
                        sum += absPortY(other, otherPort);
                        count++;
                    }
                }
            }
            bary.put(n.id, count > 0 ? sum / count : n.y + n.height * 0.5);
        }
        col.sort(Comparator.comparingDouble((LayoutNode n) -> bary.getOrDefault(n.id, (double) n.y)).thenComparing(n -> n.id));
        stackColumnInitial(col);
    }

    private static void reorderPortsInsideClusters(
                                                   List<LayoutNode> col,
                                                   Map<String, LayoutNode> allNodes,
                                                   Map<String, List<SegmentHop>> inHops,
                                                   Map<String, List<SegmentHop>> outHops) {
        for (LayoutNode n : col) {
            if (n.isDummy || n.isSource) {
                continue;
            }
            boolean changed = false;
            for (MutableCluster c : n.inClusters) {
                if (c.ports.size() <= 1) {
                    continue;
                }
                var targetY = new Object2DoubleOpenHashMap<String>(c.ports.size());
                for (FactoryPortAnchor.PortAnchor p : c.ports) {
                    double sum = 0.0;
                    int cnt = 0;
                    for (SegmentHop h : inHops.getOrDefault(n.id, List.of())) {
                        if (h.toPortId.equals(p.portId())) {
                            LayoutNode other = allNodes.get(h.fromId);
                            if (other != null) {
                                sum += absPortY(other, h.fromPortId);
                                cnt++;
                            }
                        }
                    }
                    targetY.put(p.portId(), cnt > 0 ? sum / cnt : n.y + p.relY());
                }
                c.ports.sort(
                        Comparator.comparingDouble((FactoryPortAnchor.PortAnchor p) -> targetY.getOrDefault(p.portId(), 0.0))
                                .thenComparing(FactoryPortAnchor.PortAnchor::portId));
                changed = true;
            }
            for (MutableCluster c : n.outClusters) {
                if (c.ports.size() <= 1) {
                    continue;
                }
                var targetY = new Object2DoubleOpenHashMap<String>(c.ports.size());
                for (FactoryPortAnchor.PortAnchor p : c.ports) {
                    double sum = 0.0;
                    int cnt = 0;
                    for (SegmentHop h : outHops.getOrDefault(n.id, List.of())) {
                        if (h.fromPortId.equals(p.portId())) {
                            LayoutNode other = allNodes.get(h.toId);
                            if (other != null) {
                                sum += absPortY(other, h.toPortId);
                                cnt++;
                            }
                        }
                    }
                    targetY.put(p.portId(), cnt > 0 ? sum / cnt : n.y + p.relY());
                }
                c.ports.sort(
                        Comparator
                                .comparing((FactoryPortAnchor.PortAnchor p) -> !p.primaryOutput())
                                .thenComparingDouble(p -> targetY.getOrDefault(p.portId(), 0.0))
                                .thenComparing(FactoryPortAnchor.PortAnchor::portId));
                changed = true;
            }
            if (changed) {
                n.recomputePortOffsets();
            }
        }
    }

    private static void adjacentTranspose(
                                          List<LayoutNode> col,
                                          Map<String, LayoutNode> allNodes,
                                          Map<String, List<SegmentHop>> inHops,
                                          Map<String, List<SegmentHop>> outHops) {
        if (col.size() < 2 || col.size() > 80) {
            return;
        }
        boolean improved = true;
        int passes = 0;
        while (improved && passes < 4) {
            improved = false;
            passes++;
            for (int i = 0; i < col.size() - 1; i++) {
                LayoutNode a = col.get(i);
                LayoutNode b = col.get(i + 1);
                int before = pairCrossings(a, b, allNodes, inHops, outHops);
                if (before == 0) {
                    continue;
                }
                int after = pairCrossings(b, a, allNodes, inHops, outHops);
                if (after < before) {
                    col.set(i, b);
                    col.set(i + 1, a);
                    improved = true;
                }
            }
        }
        stackColumnInitial(col);
    }

    private static int pairCrossings(
                                     LayoutNode top,
                                     LayoutNode bottom,
                                     Map<String, LayoutNode> allNodes,
                                     Map<String, List<SegmentHop>> inHops,
                                     Map<String, List<SegmentHop>> outHops) {
        int cross = 0;
        for (SegmentHop ht : inHops.getOrDefault(top.id, List.of())) {
            LayoutNode ot = allNodes.get(ht.fromId);
            if (ot == null) {
                continue;
            }
            float yt = absPortY(ot, ht.fromPortId);
            for (SegmentHop hb : inHops.getOrDefault(bottom.id, List.of())) {
                LayoutNode ob = allNodes.get(hb.fromId);
                if (ob != null && yt > absPortY(ob, hb.fromPortId) + 0.1f) {
                    cross++;
                }
            }
        }
        for (SegmentHop ht : outHops.getOrDefault(top.id, List.of())) {
            LayoutNode ot = allNodes.get(ht.toId);
            if (ot == null) {
                continue;
            }
            float yt = absPortY(ot, ht.toPortId);
            for (SegmentHop hb : outHops.getOrDefault(bottom.id, List.of())) {
                LayoutNode ob = allNodes.get(hb.toId);
                if (ob != null && yt > absPortY(ob, hb.toPortId) + 0.1f) {
                    cross++;
                }
            }
        }
        return cross;
    }

    private static void assignColumnYPav(
                                         List<LayoutNode> col,
                                         Map<String, LayoutNode> allNodes,
                                         Map<String, List<SegmentHop>> inHops,
                                         Map<String, List<SegmentHop>> outHops) {
        if (col.isEmpty()) {
            return;
        }
        int n = col.size();
        double[] target = new double[n];
        double[] weight = new double[n];
        for (int i = 0; i < n; i++) {
            LayoutNode u = col.get(i);
            List<WeightedTarget> samples = new ObjectArrayList<>();
            for (SegmentHop h : inHops.getOrDefault(u.id, List.of())) {
                LayoutNode other = allNodes.get(h.fromId);
                if (other != null) {
                    double desired = absPortY(other, h.fromPortId) - u.portRelY(h.toPortId);
                    samples.add(new WeightedTarget(desired, pavWeight(u, other)));
                }
            }
            for (SegmentHop h : outHops.getOrDefault(u.id, List.of())) {
                LayoutNode other = allNodes.get(h.toId);
                if (other != null) {
                    double desired = absPortY(other, h.toPortId) - u.portRelY(h.fromPortId);
                    samples.add(new WeightedTarget(desired, pavWeight(u, other)));
                }
            }
            if (samples.isEmpty()) {
                target[i] = u.y;
                weight[i] = 0.05;
            } else {
                target[i] = weightedMedian(samples);
                double wSum = 0.0;
                for (WeightedTarget wt : samples) {
                    wSum += wt.weight;
                }
                weight[i] = Math.max(0.05, wSum);
            }
        }

        // Pool Adjacent Violators (PAV) with exact non-overlap gaps
        List<PavBlock> blocks = new ObjectArrayList<>(n);
        for (int i = 0; i < n; i++) {
            PavBlock b = new PavBlock(i, i, target[i] * weight[i], weight[i]);
            b.topY = target[i];
            blocks.add(b);
            while (blocks.size() >= 2) {
                PavBlock prev = blocks.get(blocks.size() - 2);
                PavBlock curr = blocks.get(blocks.size() - 1);
                double prevSpan = blockSpan(col, prev.start, prev.end);
                double sep = gapBetween(col.get(prev.end), col.get(curr.start));
                if (prev.topY + prevSpan + sep <= curr.topY + 1e-6) {
                    break;
                }
                // Merge curr into prev
                double offsetFromPrevTop = prevSpan + sep;
                prev.end = curr.end;
                prev.weightedSum += curr.weightedSum - curr.weightSum * offsetFromPrevTop;
                prev.weightSum += curr.weightSum;
                prev.topY = prev.weightedSum / prev.weightSum;
                blocks.remove(blocks.size() - 1);
            }
        }
        for (PavBlock b : blocks) {
            double y = b.topY;
            for (int i = b.start; i <= b.end; i++) {
                LayoutNode node = col.get(i);
                node.y = (float) y;
                if (i < b.end) {
                    y += node.height + gapBetween(node, col.get(i + 1));
                }
            }
        }
    }

    /** Asymmetric PAV weight per v2 §4: machine->source 3.0, source->machine 0.05 to avoid ratchet drift. */
    private static double pavWeight(LayoutNode self, LayoutNode neighbor) {
        if (self.isSource && !neighbor.isSource) {
            return 3.0;
        }
        if (!self.isSource && !self.isDummy && neighbor.isSource) {
            return 0.05;
        }
        if (self.isDummy && neighbor.isSource) {
            return 0.5;
        }
        return 1.0;
    }

    private static double gapBetween(LayoutNode a, LayoutNode b) {
        if (a.isDummy || b.isDummy) {
            return dummyGapY;
        }
        if (a.isSource && b.isSource) {
            return sourceGapY;
        }
        return machineGapY;
    }

    private static double blockSpan(List<LayoutNode> col, int start, int end) {
        double sum = 0.0;
        for (int i = start; i <= end; i++) {
            sum += col.get(i).height;
            if (i < end) {
                sum += gapBetween(col.get(i), col.get(i + 1));
            }
        }
        return sum;
    }

    private static double weightedMedian(List<WeightedTarget> samples) {
        samples.sort(Comparator.comparingDouble(w -> w.value));
        double total = 0.0;
        for (WeightedTarget wt : samples) {
            total += wt.weight;
        }
        double half = total * 0.5;
        double acc = 0.0;
        for (WeightedTarget wt : samples) {
            acc += wt.weight;
            if (acc >= half) {
                return wt.value;
            }
        }
        return samples.get(samples.size() - 1).value;
    }

    private static void snapColumnY(
                                    List<LayoutNode> col,
                                    boolean towardRight,
                                    Map<String, LayoutNode> allNodes,
                                    Map<String, List<SegmentHop>> inHops,
                                    Map<String, List<SegmentHop>> outHops) {
        for (int i = 0; i < col.size(); i++) {
            LayoutNode u = col.get(i);
            List<SegmentHop> list = towardRight ? outHops.getOrDefault(u.id, List.of()) : inHops.getOrDefault(u.id, List.of());
            if (list.isEmpty()) {
                continue;
            }
            float bestDelta = Float.NaN;
            float bestAbs = Float.POSITIVE_INFINITY;
            for (SegmentHop h : list) {
                LayoutNode other = allNodes.get(towardRight ? h.toId : h.fromId);
                if (other == null || (!u.isSource && other.isSource)) {
                    continue;
                }
                float myY = u.y + u.portRelY(towardRight ? h.fromPortId : h.toPortId);
                float otherY = absPortY(other, towardRight ? h.toPortId : h.fromPortId);
                float d = otherY - myY;
                if (Math.abs(d) < bestAbs) {
                    bestAbs = Math.abs(d);
                    bestDelta = d;
                }
            }
            if (!Float.isFinite(bestDelta) || Math.abs(bestDelta) < 0.05f) {
                continue;
            }
            float minAllowed = i == 0 ? Float.NEGATIVE_INFINITY : (float) (col.get(i - 1).y + col.get(i - 1).height + gapBetween(col.get(i - 1), u));
            float maxAllowed = i == col.size() - 1 ? Float.POSITIVE_INFINITY : (float) (col.get(i + 1).y - gapBetween(u, col.get(i + 1)) - u.height);
            float candidate = u.y + bestDelta;
            if (candidate >= minAllowed && candidate <= maxAllowed) {
                u.y = candidate;
            }
        }
    }

    // endregion

    // region gutter lanes, labels & metrics

    private static int assignGutterLanes(Iterable<GutterNet> nets, Map<String, LayoutNode> allNodes) {
        List<GutterNet> active = new ObjectArrayList<>();
        for (GutterNet net : nets) {
            float min = Float.POSITIVE_INFINITY;
            float max = Float.NEGATIVE_INFINITY;
            float srcSum = 0.0f;
            float dstSum = 0.0f;
            int cnt = 0;
            for (SegmentHop h : net.hops) {
                float sy = absPortY(allNodes.get(h.fromId), h.fromPortId);
                float ty = absPortY(allNodes.get(h.toId), h.toPortId);
                min = Math.min(min, Math.min(sy, ty));
                max = Math.max(max, Math.max(sy, ty));
                srcSum += sy;
                dstSum += ty;
                cnt++;
            }
            net.minY = min;
            net.maxY = max;
            net.srcY = cnt > 0 ? srcSum / cnt : min;
            net.goingDown = cnt > 0 && dstSum >= srcSum;
            if (max - min > 0.5f) {
                active.add(net);
            } else {
                net.laneIndex = -1;
            }
        }
        // Downward nets sorted by srcY desc (rightmost = outer), upward nets by srcY asc
        active.sort((a, b) -> {
            if (a.goingDown != b.goingDown) {
                return a.goingDown ? -1 : 1;
            }
            int cmp = a.goingDown ? Float.compare(a.srcY, b.srcY) : Float.compare(b.srcY, a.srcY);
            if (cmp != 0) {
                return cmp;
            }
            return Float.compare(a.minY, b.minY);
        });
        List<List<float[]>> laneIntervals = new ObjectArrayList<>();
        for (GutterNet net : active) {
            int chosen = -1;
            for (int li = 0; li < laneIntervals.size(); li++) {
                boolean collides = false;
                for (float[] iv : laneIntervals.get(li)) {
                    if (net.minY <= iv[1] + 3.0f && iv[0] <= net.maxY + 3.0f) {
                        collides = true;
                        break;
                    }
                }
                if (!collides) {
                    chosen = li;
                    break;
                }
            }
            if (chosen < 0) {
                chosen = laneIntervals.size();
                laneIntervals.add(new ObjectArrayList<>());
            }
            laneIntervals.get(chosen).add(new float[] { net.minY, net.maxY });
            net.laneIndex = chosen;
        }
        return laneIntervals.size();
    }

    private static float[] computeLabelAnchor(List<FloatPos> pts, boolean loopBack, float[] gutterX, int numGutters) {
        if (pts.size() < 2) {
            return new float[] { 0.0f, 0.0f };
        }
        if (loopBack && pts.size() >= 4) {
            FloatPos p2 = pts.get(2);
            FloatPos p3 = pts.get(3);
            return new float[] { (float) ((p2.x() + p3.x()) * 0.5), (float) p2.y() };
        }
        FloatPos p0 = pts.get(0);
        FloatPos p1 = pts.get(1);
        float segLen = (float) Math.abs(p1.x() - p0.x());
        float lx = (pts.size() == 2) ? (float) ((p0.x() + p1.x()) * 0.5) : (float) (p0.x() + Math.min(labelCorridorWidth * 0.5f, Math.max(12.0f, segLen * 0.5f)));
        return new float[] { lx, (float) p0.y() };
    }

    private static List<EdgeLabel> resolveLabelCollisions(List<EdgeLabel> raw) {
        List<EdgeLabel> sorted = new ObjectArrayList<>(raw);
        sorted.sort(Comparator.comparing((EdgeLabel l) -> !l.trunkLabel()).thenComparingDouble(EdgeLabel::x).thenComparingDouble(EdgeLabel::y));
        List<float[]> placed = new ObjectArrayList<>(sorted.size());
        List<EdgeLabel> out = new ObjectArrayList<>(sorted.size());
        float boxW = 46.0f;
        float boxH = 10.0f;
        for (EdgeLabel l : sorted) {
            float y = l.y();
            int tries = 0;
            while (tries < 6 && collidesBox(placed, l.x(), y, boxW, boxH)) {
                int step = (tries / 2) + 1;
                y = l.y() + ((tries % 2 == 0) ? -step * boxH : step * boxH);
                tries++;
            }
            placed.add(new float[] { l.x(), y });
            out.add(
                    new EdgeLabel(
                            l.edgeId(),
                            l.fromPortId(),
                            l.fromNodeId(),
                            l.resource(),
                            l.ratePerSecond(),
                            l.catalystPerMachine(),
                            l.catalyst(),
                            l.trunkLabel(),
                            l.loopBack(),
                            l.bottleneck(),
                            l.x(),
                            y));
        }
        return out;
    }

    private static boolean collidesBox(List<float[]> placed, float x, float y, float w, float h) {
        for (float[] b : placed) {
            if (Math.abs(b[0] - x) < w && Math.abs(b[1] - y) < h) {
                return true;
            }
        }
        return false;
    }

    private record CrossingStats(int visualCrossings, int rawCrossings, Set<String> crossingPairs) {}

    private static CrossingStats computeCrossings(List<RoutedEdge> edges, boolean bundle) {
        record Seg(String edgeId, String trunkKey, boolean horiz, float c, float a, float b) {}
        List<Seg> hSegs = new ObjectArrayList<>();
        List<Seg> vSegs = new ObjectArrayList<>();
        for (RoutedEdge e : edges) {
            String tk = bundle ? e.fromPortId() : e.edgeId();
            List<FloatPos> pts = e.points();
            for (int i = 0; i < pts.size() - 1; i++) {
                float x0 = (float) pts.get(i).x();
                float y0 = (float) pts.get(i).y();
                float x1 = (float) pts.get(i + 1).x();
                float y1 = (float) pts.get(i + 1).y();
                if (Math.abs(y0 - y1) <= 0.25f && Math.abs(x0 - x1) > 0.5f) {
                    hSegs.add(new Seg(e.edgeId(), tk, true, y0, Math.min(x0, x1), Math.max(x0, x1)));
                } else if (Math.abs(x0 - x1) <= 0.25f && Math.abs(y0 - y1) > 0.5f) {
                    vSegs.add(new Seg(e.edgeId(), tk, false, x0, Math.min(y0, y1), Math.max(y0, y1)));
                }
            }
        }
        int raw = 0;
        Set<String> visualKeys = new ObjectOpenHashSet<>();
        Set<String> pairs = new ObjectOpenHashSet<>();
        for (Seg h : hSegs) {
            for (Seg v : vSegs) {
                if (h.edgeId.equals(v.edgeId)) {
                    continue;
                }
                if (v.c > h.a + 0.5f && v.c < h.b - 0.5f && h.c > v.a + 0.5f && h.c < v.b - 0.5f) {
                    raw++;
                    String ea = h.edgeId.compareTo(v.edgeId) < 0 ? h.edgeId : v.edgeId;
                    String eb = h.edgeId.compareTo(v.edgeId) < 0 ? v.edgeId : h.edgeId;
                    pairs.add(ea + "|" + eb);
                    if (!h.trunkKey.equals(v.trunkKey)) {
                        visualKeys.add(h.trunkKey + "|" + v.trunkKey + "|" + Math.round(v.c) + "|" + Math.round(h.c));
                    }
                }
            }
        }
        return new CrossingStats(visualKeys.size(), raw, pairs);
    }

    private static int countNodeOverlaps(List<NodePlacement> nodes) {
        int overlaps = 0;
        for (int i = 0; i < nodes.size(); i++) {
            NodePlacement a = nodes.get(i);
            for (int j = i + 1; j < nodes.size(); j++) {
                NodePlacement b = nodes.get(j);
                boolean xOver = a.x() < b.maxX() - 0.25f && b.x() < a.maxX() - 0.25f;
                boolean yOver = a.y() < b.maxY() - 0.25f && b.y() < a.maxY() - 0.25f;
                if (xOver && yOver) {
                    overlaps++;
                }
            }
        }
        return overlaps;
    }

    private static void appendPoint(List<FloatPos> pts, float x, float y) {
        if (!pts.isEmpty()) {
            FloatPos last = pts.get(pts.size() - 1);
            if (Math.abs(last.x() - x) <= 0.1f && Math.abs(last.y() - y) <= 0.1f) {
                return;
            }
        }
        pts.add(new FloatPos(x, y));
    }

    private record MultiSourcePinPlan(Object2FloatMap<String> pinYByEdgeId, List<MultiSourceJunction> junctions) {}

    private static MultiSourcePinPlan computeMultiSourcePins(
                                                             List<MutableEdge> edges,
                                                             Map<String, List<String>> originKeysByInputPort,
                                                             Map<String, NodePlacement> finalNodesById,
                                                             Map<String, LayoutNode> allNodes,
                                                             List<Map<String, GutterNet>> gutterNets,
                                                             int numGutters,
                                                             FactoryViewOptions opts,
                                                             Object2FloatMap<String> loopLaneY,
                                                             float maxRealBottom) {
        Map<String, List<MutableEdge>> incomingByPort = new Object2ObjectLinkedOpenHashMap<>();
        for (MutableEdge e : edges) {
            if (originKeysByInputPort.getOrDefault(e.toPortId, List.of()).size() > 1) {
                incomingByPort.computeIfAbsent(e.toPortId, ignored -> new ObjectArrayList<>(2)).add(e);
            }
        }
        if (incomingByPort.isEmpty()) {
            return new MultiSourcePinPlan(Object2FloatMaps.emptyMap(), List.of());
        }
        var result = new Object2FloatOpenHashMap<String>();
        List<MultiSourceJunction> junctions = new ObjectArrayList<>(incomingByPort.size());
        for (Map.Entry<String, List<MutableEdge>> entry : incomingByPort.entrySet()) {
            List<MutableEdge> incoming = entry.getValue();
            if (incoming.size() <= 1) {
                continue;
            }
            NodePlacement targetNode = finalNodesById.get(incoming.get(0).toNodeId);
            if (targetNode == null) {
                continue;
            }
            FactoryPortAnchor.PortAnchor pv = targetNode.portsById().get(entry.getKey());
            if (pv == null) {
                continue;
            }
            float tx = targetNode.x() + pv.relX();
            float ty = targetNode.y() + pv.relY();
            record Approach(MutableEdge edge, float prevX, float prevY) {}
            List<Approach> above = new ObjectArrayList<>();
            List<Approach> level = new ObjectArrayList<>();
            List<Approach> below = new ObjectArrayList<>();
            for (MutableEdge e : incoming) {
                float prevX;
                float prevY;
                if (e.loopBack) {
                    prevX = tx - loopStubX;
                    prevY = loopLaneY.getOrDefault(e.id, maxRealBottom + loopLaneBasePad);
                } else if (!e.hops.isEmpty()) {
                    SegmentHop last = e.hops.get(e.hops.size() - 1);
                    LayoutNode fn = allNodes.get(last.fromId);
                    float sx = fn == null ? tx - 40.0f : (fn.isDummy ? fn.x : fn.x + fn.width);
                    prevY = absPortY(fn, last.fromPortId);
                    String netKey = opts.bundleTrunks() ? e.fromPortId : e.id;
                    GutterNet net = (last.gutter >= 0 && last.gutter < numGutters) ? gutterNets.get(last.gutter).get(netKey) : null;
                    prevX = (net != null && net.laneIndex >= 0) ? net.laneX : (sx + tx) * 0.5f;
                } else {
                    prevX = tx - 40.0f;
                    prevY = ty;
                }
                Approach app = new Approach(e, prevX, prevY);
                if (prevY < ty - 0.5f) {
                    above.add(app);
                } else if (prevY > ty + 0.5f) {
                    below.add(app);
                } else {
                    level.add(app);
                }
            }
            // Rightmost upper lanes take higher pins so leftmost upper lanes pass cleanly underneath without crossing.
            above.sort(
                    Comparator.comparingDouble((Approach a) -> -a.prevX())
                            .thenComparingDouble(Approach::prevY)
                            .thenComparing(a -> a.edge().id));
            // Leftmost lower lanes take higher pins so rightmost lower lanes stay underneath without crossing.
            below.sort(
                    Comparator.comparingDouble(Approach::prevX)
                            .thenComparingDouble(Approach::prevY)
                            .thenComparing(a -> a.edge().id));
            level.sort(Comparator.comparing(a -> a.edge().id));
            List<Approach> ordered = new ObjectArrayList<>(incoming.size());
            ordered.addAll(above);
            ordered.addAll(level);
            ordered.addAll(below);
            int k = ordered.size();
            float span = k == 2 ? multiSourceCompactSpan : Math.min(multiSourceMaxPinSpan, (k - 1) * 5.0f);
            float step = span / (k - 1);
            List<String> orderedOrigins = new ObjectArrayList<>(k);
            var pinYs = new FloatArrayList(k);
            for (int i = 0; i < k; i++) {
                float pinY = ty - span * 0.5f + i * step;
                MutableEdge me = ordered.get(i).edge();
                result.put(me.id, pinY);
                orderedOrigins.add(me.fromNodeId);
                pinYs.add(pinY);
            }
            junctions.add(
                    new MultiSourceJunction(
                            entry.getKey(),
                            targetNode.nodeId(),
                            tx,
                            ty,
                            List.copyOf(orderedOrigins),
                            FloatList.of(pinYs.toFloatArray())));
        }
        return new MultiSourcePinPlan(result, List.copyOf(junctions));
    }

    private static List<FloatPos> simplifyOrthogonal(List<FloatPos> pts) {
        if (pts.size() <= 2) {
            return List.copyOf(pts);
        }
        List<FloatPos> out = new ObjectArrayList<>(pts.size());
        out.add(pts.get(0));
        for (int i = 1; i < pts.size() - 1; i++) {
            FloatPos a = out.get(out.size() - 1);
            FloatPos b = pts.get(i);
            FloatPos c = pts.get(i + 1);
            boolean sameX = Math.abs(a.x() - b.x()) <= 0.1f && Math.abs(b.x() - c.x()) <= 0.1f;
            boolean sameY = Math.abs(a.y() - b.y()) <= 0.1f && Math.abs(b.y() - c.y()) <= 0.1f;
            if (!sameX && !sameY) {
                out.add(b);
            }
        }
        out.add(pts.get(pts.size() - 1));
        return List.copyOf(out);
    }

    private static float absPortY(@Nullable LayoutNode node, String portId) {
        if (node == null) {
            return 0.0f;
        }
        return node.y + node.portRelY(portId);
    }

    // endregion

    // region internal structs

    private static final class RawLink {

        final String fromNodeId;
        final boolean fromSourceCard;
        final String toNodeId;
        final StackKey resource;
        final boolean catalyst;
        final boolean byproduct;
        final double ratePerSecond;
        final long catalystPerMachine;

        RawLink(String fromNodeId, boolean fromSourceCard, String toNodeId, StackKey resource, boolean catalyst, boolean byproduct, double ratePerSecond, long catalystPerMachine) {
            this.fromNodeId = fromNodeId;
            this.fromSourceCard = fromSourceCard;
            this.toNodeId = toNodeId;
            this.resource = resource;
            this.catalyst = catalyst;
            this.byproduct = byproduct;
            this.ratePerSecond = ratePerSecond;
            this.catalystPerMachine = catalystPerMachine;
        }
    }

    private static final class MutableCluster {

        final PresentationGroup group;
        final boolean input;
        final List<FactoryPortAnchor.PortAnchor> ports = new ObjectArrayList<>();

        MutableCluster(PresentationGroup group, boolean input) {
            this.group = group;
            this.input = input;
        }

        float height() {
            return clusterHeaderHeight + ports.size() * portRowHeight + clusterPadBottom;
        }
    }

    private static final class LayoutNode {

        final String id;
        final boolean isSource;
        final boolean isDummy;
        final FactoryPlanSnapshot.@Nullable FactoryStep step;
        final FactoryPortAnchor.@Nullable SourceCardModel source;
        final List<MutableCluster> inClusters;
        final List<MutableCluster> outClusters;
        final Object2FloatMap<String> portRelY = new Object2FloatOpenHashMap<>(4);
        final float width;
        final float height;
        final float ioHeight;
        final float contextHeight;
        int layer;
        int orderInLayer;
        float x;
        float y;
        float manualDx;
        float manualDy;

        private LayoutNode(
                           String id,
                           boolean isSource,
                           boolean isDummy,
                           FactoryPlanSnapshot.@Nullable FactoryStep step,
                           FactoryPortAnchor.@Nullable SourceCardModel source,
                           List<MutableCluster> inClusters,
                           List<MutableCluster> outClusters,
                           float width,
                           float height,
                           float ioHeight,
                           float contextHeight) {
            this.id = id;
            this.isSource = isSource;
            this.isDummy = isDummy;
            this.step = step;
            this.source = source;
            this.inClusters = inClusters;
            this.outClusters = outClusters;
            this.width = width;
            this.height = height;
            this.ioHeight = ioHeight;
            this.contextHeight = contextHeight;
        }

        static LayoutNode machine(
                                  FactoryPlanSnapshot.FactoryStep step,
                                  List<MutableCluster> inClusters,
                                  List<MutableCluster> outClusters,
                                  float ctxH) {
            float inH = clustersHeight(inClusters);
            float outH = clustersHeight(outClusters);
            float ioH = Math.max(portRowHeight + 6.0f, Math.max(inH, outH) + ioPadTop + ioPadBottom);
            float h = headerHeight + ioH + valueBandHeight + ctxH;
            return new LayoutNode(step.stepId(), false, false, step, null, inClusters, outClusters, cardWidth, h, ioH, ctxH);
        }

        static LayoutNode source(FactoryPortAnchor.SourceCardModel model, PresentationGroup grp, boolean connected) {
            MutableCluster out = new MutableCluster(grp, false);
            FactoryPortAnchor.PortAnchor p = new FactoryPortAnchor.PortAnchor(
                    FactoryPortAnchor.portId(model.nodeId(), false, model.resource()),
                    model.nodeId(),
                    model.resource(),
                    false,
                    model.isOneTimeTool(),
                    false,
                    true,
                    1.0f,
                    model.totalRatePerSecond(),
                    model.totalOneTimeCount(),
                    grp.id(),
                    grp.sortOrder(),
                    model.shape(),
                    sourceCardWidth,
                    sourceCardHeight * 0.5f,
                    connected,
                    false,
                    false,
                    false,
                    null,
                    model.sourceKind(),
                    List.of());
            out.ports.add(p);
            LayoutNode n = new LayoutNode(model.nodeId(), true, false, null, model, List.of(), List.of(out), sourceCardWidth, sourceCardHeight, 0, 0);
            n.portRelY.put(p.portId(), sourceCardHeight * 0.5f);
            return n;
        }

        static LayoutNode dummy(String id, int layer) {
            LayoutNode n = new LayoutNode(id, false, true, null, null, List.of(), List.of(), 4.0f, 4.0f, 0, 0);
            n.layer = layer;
            n.portRelY.put(id + ":p", 2.0f);
            return n;
        }

        private static float clustersHeight(List<MutableCluster> list) {
            if (list.isEmpty()) {
                return 0.0f;
            }
            float sum = 0.0f;
            for (int i = 0; i < list.size(); i++) {
                sum += list.get(i).height();
                if (i < list.size() - 1) {
                    sum += clusterGap;
                }
            }
            return sum;
        }

        int kindRank() {
            return isSource ? 0 : (isDummy ? 2 : 1);
        }

        void recomputePortOffsets() {
            if (isSource || isDummy) {
                return;
            }
            portRelY.clear();
            float cy = headerHeight + ioPadTop;
            for (MutableCluster c : inClusters) {
                float py = cy + clusterHeaderHeight + portRowHeight * 0.5f;
                for (int i = 0; i < c.ports.size(); i++) {
                    FactoryPortAnchor.PortAnchor p = c.ports.get(i).withRelY(py);
                    c.ports.set(i, p);
                    portRelY.put(p.portId(), py);
                    py += portRowHeight;
                }
                cy += c.height() + clusterGap;
            }
            cy = headerHeight + ioPadTop;
            for (MutableCluster c : outClusters) {
                float py = cy + clusterHeaderHeight + portRowHeight * 0.5f;
                for (int i = 0; i < c.ports.size(); i++) {
                    FactoryPortAnchor.PortAnchor p = c.ports.get(i).withRelY(py);
                    c.ports.set(i, p);
                    portRelY.put(p.portId(), py);
                    py += portRowHeight;
                }
                cy += c.height() + clusterGap;
            }
        }

        float portRelY(String portId) {
            return portRelY.getOrDefault(portId, height * 0.5f);
        }

        NodePlacement freeze(Set<String> connectedPorts, Map<String, List<String>> originKeysByInputPort) {
            Map<String, FactoryPortAnchor.PortAnchor> portMap = new Object2ObjectLinkedOpenHashMap<>();
            List<FactoryPortAnchor.ClusterBox> frozenIn = new ObjectArrayList<>(inClusters.size());
            float cy = headerHeight + ioPadTop;
            for (MutableCluster c : inClusters) {
                List<FactoryPortAnchor.PortAnchor> fps = new ObjectArrayList<>(c.ports.size());
                for (FactoryPortAnchor.PortAnchor p : c.ports) {
                    List<String> origins = originKeysByInputPort.getOrDefault(p.portId(), List.of());
                    FactoryPortAnchor.PortAnchor updated = p.withConnectionState(connectedPorts.contains(p.portId()), origins.size() > 1, origins);
                    fps.add(updated);
                    portMap.put(updated.portId(), updated);
                }
                float ch = c.height();
                frozenIn.add(new FactoryPortAnchor.ClusterBox(c.group.id(), FactoryPortAnchor.groupDisplayLabel(c.group), c.group.sortOrder(), true, cardPadX, cy, ioColumnWidth, ch, fps));
                cy += ch + clusterGap;
            }
            List<FactoryPortAnchor.ClusterBox> frozenOut = new ObjectArrayList<>(outClusters.size());
            cy = headerHeight + ioPadTop;
            float outX = cardPadX + ioColumnWidth + flowBridgeWidth;
            for (MutableCluster c : outClusters) {
                List<FactoryPortAnchor.PortAnchor> fps = new ObjectArrayList<>(c.ports.size());
                for (FactoryPortAnchor.PortAnchor p : c.ports) {
                    FactoryPortAnchor.PortAnchor updated = p.withConnectionState(connectedPorts.contains(p.portId()), false, List.of());
                    fps.add(updated);
                    portMap.put(updated.portId(), updated);
                }
                float ch = isSource ? sourceCardHeight : c.height();
                frozenOut.add(new FactoryPortAnchor.ClusterBox(c.group.id(), FactoryPortAnchor.groupDisplayLabel(c.group), c.group.sortOrder(), false, isSource ? 0 : outX, isSource ? 0 : cy, isSource ? sourceCardWidth : ioColumnWidth, ch, fps));
                cy += ch + clusterGap;
            }
            return new NodePlacement(
                    id,
                    isSource,
                    step,
                    source,
                    layer,
                    orderInLayer,
                    x,
                    y,
                    width,
                    height,
                    ioHeight,
                    contextHeight,
                    List.copyOf(frozenIn),
                    List.copyOf(frozenOut),
                    Collections.unmodifiableMap(portMap));
        }
    }

    private static final class MutableEdge {

        final String id;
        final String fromNodeId;
        final String fromPortId;
        final String toNodeId;
        final String toPortId;
        final StackKey resource;
        DagEdgeRoute.EdgeKind kind;
        final boolean fromSourceCard;
        boolean byproduct;
        boolean loopBack;
        double ratePerSecond;
        long catalystPerMachine;
        final List<SegmentHop> hops = new ObjectArrayList<>();

        MutableEdge(String id, String fromNodeId, String fromPortId, String toNodeId, String toPortId, StackKey resource, DagEdgeRoute.EdgeKind kind, boolean fromSourceCard, boolean byproduct, double ratePerSecond, long catalystPerMachine) {
            this.id = id;
            this.fromNodeId = fromNodeId;
            this.fromPortId = fromPortId;
            this.toNodeId = toNodeId;
            this.toPortId = toPortId;
            this.resource = resource;
            this.kind = kind;
            this.fromSourceCard = fromSourceCard;
            this.byproduct = byproduct;
            this.ratePerSecond = ratePerSecond;
            this.catalystPerMachine = catalystPerMachine;
        }
    }

    private static final class SegmentHop {

        final MutableEdge edge;
        final int gutter;
        final String fromId;
        final String fromPortId;
        final String toId;
        final String toPortId;

        SegmentHop(MutableEdge edge, int gutter, String fromId, String fromPortId, String toId, String toPortId) {
            this.edge = edge;
            this.gutter = gutter;
            this.fromId = fromId;
            this.fromPortId = fromPortId;
            this.toId = toId;
            this.toPortId = toPortId;
        }
    }

    private static final class GutterNet {

        final String key;
        final MutableEdge edge;
        final List<SegmentHop> hops = new ObjectArrayList<>();
        float minY;
        float maxY;
        float srcY;
        boolean goingDown;
        int laneIndex = -1;
        float laneX;

        GutterNet(String key, MutableEdge edge) {
            this.key = key;
            this.edge = edge;
        }
    }

    private record WeightedTarget(double value, double weight) {}

    private static final class PavBlock {

        final int start;
        int end;
        double weightedSum;
        double weightSum;
        double topY;

        PavBlock(int start, int end, double weightedSum, double weightSum) {
            this.start = start;
            this.end = end;
            this.weightedSum = weightedSum;
            this.weightSum = weightSum;
        }
    }

    // endregion
}
