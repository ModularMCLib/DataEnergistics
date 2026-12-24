package com.fish_dan_.data_energistics.common.crafting.tree.layout;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.FactoryPlanSnapshot.*;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.*;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView.*;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.*;

/**
 * Domain projection only. CalculatorCirrus native FactoryPortLayout performs every placement,
 * SCC cut, port sorting, lane assignment, trunk, pin and label-anchor calculation.
 * The DE graph is an inventory transaction, not a continuous-rate factory snapshot. A positive
 * input/output/FlowLink token exists solely to admit a real relation to the upstream engine.
 * The authoritative DE graph is the ONLY source of quantities, original roles and identities.
 */
public final class CraftingPlanCirrusLayout {

    private CraftingPlanCirrusLayout() {}

    record NativePort(String node, boolean input, StackKey resource) {}

    record NativeLink(String from, String to, StackKey resource) {}

    record Relation(int materialId, boolean materialFlow, IntList edgeIds) {}

    record Projection(FactoryPlanSnapshot snapshot, Map<String, Integer> nodes,
                      Map<StackKey, Integer> materials, Map<NativePort, IntArrayList> portFacts,
                      Map<NativeLink, Relation> relations, Map<Integer, ViewNode> visible) {}

    record Result(Layout layout, Projection projection, FactoryPortLayout.LayoutResult nativeLayout) {}

    private static FactoryViewOptions options() {
        return FactoryViewOptions.defaults.withContextStripMode(FactoryViewOptions.ContextStripMode.hidden);
    }

    /** A native CalculatorCirrus slot; exact DE facts are retained even for inline/unconnected ports. */
    public record ReferencePort(int processId, int materialId, boolean input, int row, Point point,
                                IntList originalEdgeIds, IntList routeIds, String shape, boolean connected) {

        public ReferencePort {
            originalEdgeIds = IntList.of(originalEdgeIds.toIntArray());
            routeIds = IntList.of(routeIds.toIntArray());
        }
    }

    /** Native material-direction polyline, not the upstream minimap approximation. */
    public record ReferenceRoute(int routeId, int source, int target, boolean materialFlow, IntList originalEdgeIds, String fromPortId, String kind, int color, boolean loopBack,
                                 boolean multiSourceTarget, int multiSourceCount, ObjectList<Point> points) {

        public ReferenceRoute {
            originalEdgeIds = IntList.of(originalEdgeIds.toIntArray());
            points = FastUtilCollections.immutableList(points);
        }
    }

    public record ReferenceTee(String fromPortId, Point point, double trunkDx, double trunkDy,
                               double branchDx, double branchDy, int color) {}

    public record ReferenceLabel(int routeId, Point point, boolean trunkLabel) {}

    public record ReferenceCycle(int componentId, IntList nodeIds, IntList routeIds) {

        public ReferenceCycle {
            nodeIds = IntList.of(nodeIds.toIntArray());
            routeIds = IntList.of(routeIds.toIntArray());
        }
    }

    /** Native coordinates and their original graph identities, shared by the screen and exports. */
    public record Layout(ObjectList<PlacedNode> nodes, ObjectList<ReferenceRoute> edges, Bounds bounds,
                         ObjectList<ReferencePort> referencePorts, ObjectList<ReferenceTee> referenceTees,
                         ObjectList<ReferenceCycle> referenceCycles, ObjectList<ReferenceLabel> referenceLabels) {

        public Layout {
            nodes = FastUtilCollections.immutableList(nodes);
            edges = FastUtilCollections.immutableList(edges);
            referencePorts = FastUtilCollections.immutableList(referencePorts);
            referenceTees = FastUtilCollections.immutableList(referenceTees);
            referenceCycles = FastUtilCollections.immutableList(referenceCycles);
            referenceLabels = FastUtilCollections.immutableList(referenceLabels);
        }
    }

    public static Layout layout(ViewGraph graph) {
        return compute(graph).layout();
    }

    static Result compute(ViewGraph graph) {
        Projection p = project(graph);
        var nativeResult = FactoryPortLayout.compute(p.snapshot, options(), Map.of(), Map.of(), Map.of(), CirrusPalette.LIGHT);
        return new Result(publish(graph, p, nativeResult), p, nativeResult);
    }

    private static final class StepBuilder {

        final String id;
        final Map<StackKey, Double> inputs = new LinkedHashMap<>(), outputs = new LinkedHashMap<>();
        final Map<StackKey, List<FlowLink>> incoming = new LinkedHashMap<>();

        StepBuilder(String id) {
            this.id = id;
        }

        FactoryStep freeze() {
            return new FactoryStep(id, Collections.unmodifiableMap(inputs), Collections.unmodifiableMap(outputs),
                    Map.of(), List.of(), Collections.unmodifiableMap(incoming), 0, false);
        }
    }

    private static Projection project(ViewGraph view) {
        CraftingPlanGraph graph = view.source();
        Map<Integer, ViewNode> visible = new TreeMap<>();
        for (ViewNode n : view.nodes()) visible.put(n.id(), n);
        Map<Integer, Edge> byId = new HashMap<>();
        Map<Integer, Set<Integer>> allProducers = new HashMap<>();
        for (Edge e : graph.edges()) {
            byId.put(e.id(), e);
            if (e.role() == Role.OUTPUT || e.role() == Role.REMAINDER)
                allProducers.computeIfAbsent(e.source(), k -> new HashSet<>()).add(e.target());
        }
        Set<Integer> retained = new LinkedHashSet<>();
        for (ViewEdge edge : view.edges()) for (int id : edge.originalEdgeIds()) retained.add(id);
        Map<Integer, List<Edge>> inputs = new TreeMap<>(), outputs = new TreeMap<>();
        List<Edge> diagnostics = new ArrayList<>();
        for (int id : retained) {
            Edge e = byId.get(id);
            if (e == null) continue;
            if (!visible.containsKey(e.source()) || !visible.containsKey(e.target())) continue;
            switch (e.role()) {
                case INPUT -> inputs.computeIfAbsent(e.target(), k -> new ArrayList<>()).add(e);
                case OUTPUT, REMAINDER -> outputs.computeIfAbsent(e.source(), k -> new ArrayList<>()).add(e);
                case DIAGNOSTIC -> diagnostics.add(e);
            }
        }
        Set<Integer> diagnosticMaterials = new HashSet<>();
        for (Edge e : diagnostics) {
            diagnosticMaterials.add(e.source());
            diagnosticMaterials.add(e.target());
        }
        Set<AEKey> seeds = new HashSet<>();
        for (Cycle cycle : graph.cycles()) seeds.addAll(cycle.minimumSeed().keySet());
        Map<Integer, String> ids = new TreeMap<>();
        Map<String, Integer> nodeMap = new LinkedHashMap<>();
        Map<Integer, StackKey> keyMap = new TreeMap<>();
        Map<StackKey, Integer> materials = new LinkedHashMap<>();
        Map<String, StepBuilder> steps = new LinkedHashMap<>();
        Map<StackKey, Double> rawSources = new LinkedHashMap<>();
        Map<StackKey, SourceKind> sourceKinds = new LinkedHashMap<>();
        Map<Integer, Integer> directProducer = new HashMap<>();
        Map<NativePort, IntArrayList> facts = new LinkedHashMap<>();
        Map<NativeLink, Relation> links = new LinkedHashMap<>();
        List<FactoryByproduct> byproducts = new ArrayList<>();

        // Preserve stable actual stage order for upstream deterministic ties.
        visible.values().stream().filter(n -> n.sourceNode() instanceof Process)
                .sorted(Comparator.comparingInt(n -> ((Process) n.sourceNode()).stageIndex()))
                .forEach(n -> {
                    Process pr = (Process) n.sourceNode();
                    String id = String.format(Locale.ROOT, "p:%09d:%09d", pr.stageIndex(), pr.id());
                    ids.put(pr.id(), id);
                    nodeMap.put(id, pr.id());
                    steps.put(id, new StepBuilder(id));
                });
        for (ViewNode n : visible.values()) if (n.sourceNode() instanceof Material m) {
            StackKey key = key(m);
            keyMap.put(m.id(), key);
            materials.put(key, m.id());
            var out = outputs.getOrDefault(m.id(), List.of());
            var distinct = out.stream().map(Edge::target).distinct().toList();
            Set<Integer> producers = allProducers.getOrDefault(m.id(), Set.of());
            // Folding and local inspection must never turn a shared material into
            // an exclusive producer allocation. The complete authoritative graph
            // proves uniqueness; the visible graph merely selects its relations.
            boolean simple = distinct.size() == 1 && producers.size() == 1 && m.stored().signum() == 0 && m.missing().signum() == 0 && m.unresolved().signum() == 0 && !seeds.contains(m.key()) && !diagnosticMaterials.contains(m.id());
            if (simple) {
                // No source allocation is invented: every input can only come from this
                // one actual producer. Terminal output remains on its native output slot.
                directProducer.put(m.id(), distinct.getFirst());
            } else if (producers.isEmpty() && !diagnosticMaterials.contains(m.id())) {
                String id = FactoryPlanSnapshot.sourceNodeId(key);
                ids.put(m.id(), id);
                nodeMap.put(id, m.id());
                rawSources.put(key, 1d);
                sourceKinds.put(key, m.stored().signum() > 0 ? SourceKind.stock :
                        m.missing().signum() > 0 || m.unresolved().signum() > 0 ? SourceKind.supplement : SourceKind.assumed);
            } else {
                // A real material pool, including an unexplored production frontier,
                // never a fake raw source, recipe or invented producer split.
                String id = String.format(Locale.ROOT, "pool:%09d", m.id());
                ids.put(m.id(), id);
                nodeMap.put(id, m.id());
                steps.put(id, new StepBuilder(id));
            }
        }

        // Each actual production/return port owns its original edge identities.
        // Insertion primary-first lets the unchanged native output order honor the actual primary product.
        for (var entry : outputs.entrySet()) {
            StackKey key = keyMap.get(entry.getKey());
            for (Edge e : entry.getValue()) {
                String from = ids.get(e.target());
                StepBuilder step = steps.get(from);
                step.outputs.put(key, 1d);
                addFact(facts, new NativePort(from, false, key), e.id());
                Process pr = (Process) visible.get(e.target()).sourceNode();
                boolean secondary = e.role() == Role.REMAINDER || !pr.primaryOutput().equals(((Material) visible.get(e.source()).sourceNode()).key());
                if (secondary) byproducts.add(new FactoryByproduct(key, 1,
                        inputs.containsKey(e.source()) ? ByproductPolicy.preferRecycle : ByproductPolicy.allowSurplus, from, false));
                if (!directProducer.containsKey(e.source())) {
                    String to = ids.get(e.source());
                    addFact(facts, new NativePort(to, true, key), e.id());
                    link(steps, links, from, to, key, e.source(), true, secondary, IntList.of(e.id()));
                }
            }
        }
        // Reorder only the projection's source output facts (not the native geometry algorithm).
        for (ViewNode n : visible.values()) if (n.sourceNode() instanceof Process pr) {
            StepBuilder b = steps.get(ids.get(pr.id()));
            StackKey first = null;
            for (var key : b.outputs.keySet()) if (((Material) visible.get(materials.get(key)).sourceNode()).key().equals(pr.primaryOutput())) {
                first = key;
                break;
            }
            if (first != null) {
                var ordered = new LinkedHashMap<StackKey, Double>();
                ordered.put(first, b.outputs.get(first));
                ordered.putAll(b.outputs);
                b.outputs.clear();
                b.outputs.putAll(ordered);
            }
        }
        // Consumer ports stay their exact individual records. For a uniquely produced
        // intermediate, the original production record may be referenced by several outgoing
        // routes, but this is not an allocation of its total output.
        for (var entry : inputs.entrySet()) {
            int materialId = entry.getKey();
            StackKey key = keyMap.get(materialId);
            for (Edge e : entry.getValue()) {
                String to = ids.get(e.source());
                addFact(facts, new NativePort(to, true, key), e.id());
                if (directProducer.containsKey(materialId)) {
                    int producer = directProducer.get(materialId);
                    String from = ids.get(producer);
                    var exact = new IntArrayList();
                    for (Edge out : outputs.getOrDefault(materialId, List.of())) exact.add(out.id());
                    exact.add(e.id());
                    Process pr = (Process) visible.get(producer).sourceNode();
                    boolean secondary = outputs.get(materialId).stream().allMatch(x -> x.role() == Role.REMAINDER) || !pr.primaryOutput().equals(((Material) visible.get(materialId).sourceNode()).key());
                    link(steps, links, from, to, key, materialId, true, secondary, exact);
                } else {
                    String from = ids.get(materialId);
                    addFact(facts, new NativePort(from, false, key), e.id());
                    if (steps.containsKey(from)) steps.get(from).outputs.put(key, 1d);
                    link(steps, links, from, to, key, materialId, true, false, IntList.of(e.id()));
                }
            }
        }
        // Diagnostic records are layout relations only. Their original direction and
        // DIAGNOSTIC role remain exclusive; they are never counted as material or rate.
        for (Edge e : diagnostics) {
            String from = ids.get(e.source()), to = ids.get(e.target());
            StackKey key = keyMap.get(e.target());
            steps.get(from).outputs.put(key, 1d);
            addFact(facts, new NativePort(from, false, key), e.id());
            addFact(facts, new NativePort(to, true, key), e.id());
            link(steps, links, from, to, key, e.target(), false, false, IntList.of(e.id()));
        }
        Map<StackKey, Double> target = new LinkedHashMap<>();
        StackKey root = keyMap.get(view.rootId());
        if (root == null && visible.get(view.rootId()) != null && visible.get(view.rootId()).sourceNode() instanceof Process pr) {
            for (var e : keyMap.entrySet()) if (((Material) visible.get(e.getKey()).sourceNode()).key().equals(pr.primaryOutput())) {
                root = e.getValue();
                break;
            }
        }
        if (root != null) target.put(root, 1d);
        var snapshot = new FactoryPlanSnapshot(steps.values().stream().map(StepBuilder::freeze).toList(),
                rawSources, sourceKinds, target, List.copyOf(byproducts));
        return new Projection(snapshot, nodeMap, materials, facts, links, visible);
    }

    private static StackKey key(Material m) {
        var type = m.key().getType();
        Namespace group = type == AEKeyType.items() ? Namespace.ofMc("item") :
                type == AEKeyType.fluids() ? Namespace.ofMc("fluid") : Namespace.parse(type.getId().toString());
        return new StackKey(m.key().getId().toString() + "#" + m.id(), group);
    }

    private static void addFact(Map<NativePort, IntArrayList> facts, NativePort key, int id) {
        var list = facts.computeIfAbsent(key, k -> new IntArrayList());
        if (!list.contains(id)) list.add(id);
    }

    private static void link(Map<String, StepBuilder> steps, Map<NativeLink, Relation> links, String from, String to, StackKey key,
                             int material, boolean flow, boolean byproduct, IntList originals) {
        StepBuilder dest = Objects.requireNonNull(steps.get(to), "Native relation target");
        dest.inputs.put(key, 1d);
        NativeLink lk = new NativeLink(from, to, key);
        Relation old = links.get(lk);
        if (old == null) {
            links.put(lk, new Relation(material, flow, IntList.of(originals.toIntArray())));
            dest.incoming.computeIfAbsent(key, k -> new ArrayList<>()).add(new FlowLink(from, FactoryPlanSnapshot.isSourceNodeId(from), 1, byproduct));
        } else {
            var merged = new IntArrayList(old.edgeIds);
            for (int x : originals) if (!merged.contains(x)) merged.add(x);
            links.put(lk, new Relation(material, flow, IntList.of(merged.toIntArray())));
        }
    }

    private static Layout publish(ViewGraph view, Projection p, FactoryPortLayout.LayoutResult nativeResult) {
        double dx = -nativeResult.contentMinX(), dy = -nativeResult.contentMinY();
        ObjectList<PlacedNode> cards = new ObjectArrayList<>();
        for (var n : nativeResult.nodes()) {
            Integer id = p.nodes.get(n.nodeId());
            if (id == null) throw new IllegalStateException("Unknown native card " + n.nodeId());
            cards.add(new PlacedNode(p.visible.get(id), n.x() + dx, n.y() + dy, n.width(), n.height()));
        }
        ObjectList<ReferenceRoute> routes = new ObjectArrayList<>();
        Map<String, Integer> routeById = new HashMap<>();
        Map<String, IntArrayList> portRoutes = new HashMap<>();

        for (var e : nativeResult.edges()) {
            Relation ref = p.relations.get(new NativeLink(e.fromNodeId(), e.toNodeId(), e.resource()));
            if (ref == null) throw new IllegalStateException("Native route without original relation " + e.edgeId());
            int from = p.nodes.get(e.fromNodeId()), to = p.nodes.get(e.toNodeId()), id = routes.size();
            routeById.put(e.edgeId(), id);
            portRoutes.computeIfAbsent(e.fromPortId(), k -> new IntArrayList()).add(id);
            portRoutes.computeIfAbsent(e.toPortId(), k -> new IntArrayList()).add(id);
            ObjectList<Point> points = new ObjectArrayList<>();
            for (var a : e.points()) points.add(new Point(a.x() + dx, a.y() + dy));
            int color = nativeResult.coloring().colorForEdge(e.edgeId(), 0xff435771);
            // Navigation follows demand. The polyline itself always retains the native material direction.
            routes.add(new ReferenceRoute(id, ref.materialFlow ? to : from, ref.materialFlow ? from : to,
                    ref.materialFlow, ref.edgeIds, e.fromPortId(), e.kind().name(), color, e.loopBack(),
                    e.multiSourceTarget(), e.multiSourceCount(), points));
        }
        ObjectList<ReferencePort> ports = new ObjectArrayList<>();
        for (var n : nativeResult.nodes()) {
            int node = p.nodes.get(n.nodeId());
            for (var clusters : List.of(n.inputClusters(), n.outputClusters())) {
                int row = 0;
                for (var cluster : clusters) for (var port : cluster.ports()) {
                    int material = p.materials.get(port.resource());
                    IntList originals = p.portFacts.getOrDefault(new NativePort(n.nodeId(), port.input(), port.resource()), new IntArrayList());
                    IntList connected = portRoutes.getOrDefault(port.portId(), new IntArrayList());
                    Point point = new Point(n.x() + port.relX() + dx, n.y() + port.relY() + dy);
                    ports.add(new ReferencePort(node, material, port.input(), row, point, originals, connected, port.shape().name(), port.connected()));
                    row++;
                }
            }
        }
        ObjectList<ReferenceTee> tees = new ObjectArrayList<>();
        for (var trunk : nativeResult.trunks()) for (var t : trunk.tees()) tees.add(new ReferenceTee(trunk.fromPortId(),
                new Point(t.x() + dx, t.y() + dy), t.trunkDx(), t.trunkDy(), t.branchDx(), t.branchDy(),
                nativeResult.coloring().colorForEdge(trunk.representativeEdgeId(), 0xff435771)));
        ObjectList<ReferenceLabel> labels = new ObjectArrayList<>();
        for (var l : nativeResult.labels()) if (routeById.containsKey(l.edgeId())) labels.add(new ReferenceLabel(routeById.get(l.edgeId()),
                new Point(l.x() + dx, l.y() + dy), l.trunkLabel()));
        ObjectList<ReferenceCycle> cycles = new ObjectArrayList<>();
        Map<Integer, IntArrayList> members = new TreeMap<>();
        for (ViewNode n : p.visible.values()) if (n.cyclic()) members.computeIfAbsent(n.componentId(), k -> new IntArrayList()).add(n.id());
        Map<Integer, Edge> original = new HashMap<>();
        for (Edge e : view.source().edges()) original.put(e.id(), e);
        for (var entry : members.entrySet()) {
            var rr = new IntArrayList();
            for (int r = 0; r < routes.size(); r++) for (int originalId : routes.get(r).originalEdgeIds()) {
                Edge e = original.get(originalId);
                if (entry.getValue().contains(e.source()) && entry.getValue().contains(e.target())) {
                    rr.add(r);
                    break;
                }
            }
            cycles.add(new ReferenceCycle(entry.getKey(), entry.getValue(), rr));
        }
        Bounds bounds = new Bounds(0, 0, nativeResult.contentMaxX() - nativeResult.contentMinX(), nativeResult.contentMaxY() - nativeResult.contentMinY());
        return new Layout(cards, routes, bounds, ports, tees, cycles, labels);
    }
}
