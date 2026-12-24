package com.fish_dan_.data_energistics.common.crafting.tree.layout;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.FactoryPlan.*;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.*;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView.*;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2DoubleLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMaps;
import it.unimi.dsi.fastutil.objects.Object2FloatMaps;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Screen and export geometry. Only the original edges carry quantities. */
public record PlanLayout(ObjectList<PlacedNode> nodes, ObjectList<Route> edges, Bounds bounds,
                         ObjectList<Port> ports, ObjectList<Junction> junctions,
                         ObjectList<Loop> cycles, ObjectList<EdgeLabel> labels) {

    public PlanLayout {
        nodes = FastUtilCollections.immutableList(nodes);
        edges = FastUtilCollections.immutableList(edges);
        ports = FastUtilCollections.immutableList(ports);
        junctions = FastUtilCollections.immutableList(junctions);
        cycles = FastUtilCollections.immutableList(cycles);
        labels = FastUtilCollections.immutableList(labels);
    }

    private record PortKey(String node, boolean input, StackKey resource) {}

    private record LinkKey(String from, String to, StackKey resource) {}

    private record Relation(boolean materialFlow, IntList edgeIds) {}

    private record Projection(FactoryPlan plan, Object2IntMap<String> nodes,
                              Object2IntMap<StackKey> materials, Object2ObjectMap<PortKey, IntList> portFacts,
                              Object2ObjectMap<LinkKey, Relation> relations, Int2ObjectMap<ViewNode> visible,
                              Int2ObjectMap<Edge> edges) {}

    private static LayoutOptions options() {
        return LayoutOptions.defaults.withContextStripMode(LayoutOptions.ContextStripMode.hidden);
    }

    /** A port retains its original edges even when its wire is hidden. */
    public record Port(int processId, int materialId, boolean input, int row, Point point,
                       IntList originalEdgeIds, IntList routeIds, boolean connected) {

        public Port {
            originalEdgeIds = IntList.of(originalEdgeIds.toIntArray());
            routeIds = IntList.of(routeIds.toIntArray());
        }
    }

    /** The path follows material flow. Source and target follow demand for keyboard navigation. */
    public record Route(int routeId, int source, int target, boolean materialFlow, IntList originalEdgeIds, String fromPortId, String kind, int color, boolean loopBack,
                        boolean multiSourceTarget, int multiSourceCount, ObjectList<Point> points) {

        public Route {
            originalEdgeIds = IntList.of(originalEdgeIds.toIntArray());
            points = FastUtilCollections.immutableList(points);
        }
    }

    public record Junction(String fromPortId, Point point, double trunkDx, double trunkDy,
                           double branchDx, double branchDy, int color) {}

    public record EdgeLabel(int routeId, Point point, boolean trunkLabel) {}

    public record Loop(IntList nodeIds, IntList routeIds) {

        public Loop {
            nodeIds = IntList.of(nodeIds.toIntArray());
            routeIds = IntList.of(routeIds.toIntArray());
        }
    }

    public static PlanLayout compute(ViewGraph graph) {
        Projection p = project(graph);
        var layout = FactoryPortLayout.compute(p.plan, options(), Map.of(), Map.of(), Object2IntMaps.emptyMap(), CirrusPalette.LIGHT);
        return publish(p, layout);
    }

    private static final class StepBuilder {

        final String id;
        final Object2DoubleLinkedOpenHashMap<StackKey> inputs = new Object2DoubleLinkedOpenHashMap<>(4);
        final Object2DoubleLinkedOpenHashMap<StackKey> outputs = new Object2DoubleLinkedOpenHashMap<>(2);
        final Object2ObjectMap<StackKey, ObjectList<FlowLink>> incoming = new Object2ObjectLinkedOpenHashMap<>(4);

        StepBuilder(String id) {
            this.id = id;
        }

        FactoryStep freeze() {
            return new FactoryStep(id, Object2DoubleMaps.unmodifiable(inputs), Object2DoubleMaps.unmodifiable(outputs),
                    Object2FloatMaps.emptyMap(), ObjectList.of(), Object2ObjectMaps.unmodifiable(incoming), 0, false);
        }
    }

    private static Projection project(ViewGraph view) {
        CraftingPlanGraph graph = view.source();
        var visible = new Int2ObjectAVLTreeMap<ViewNode>();
        for (ViewNode n : view.nodes()) visible.put(n.id(), n);
        var byId = new Int2ObjectOpenHashMap<Edge>(graph.edges().size());
        // Graph IDs are non-negative. A repeated producer can contribute multiple original edges.
        var producers = new Int2IntOpenHashMap();
        producers.defaultReturnValue(-1);
        for (Edge e : graph.edges()) {
            byId.put(e.id(), e);
            if (e.role() == Role.OUTPUT || e.role() == Role.REMAINDER)
                producers.mergeInt(e.source(), e.target(), (int a, int b) -> a == b ? a : -2);
        }
        var retained = new IntLinkedOpenHashSet();
        for (ViewEdge edge : view.edges()) retained.addAll(edge.originalEdgeIds());
        var inputs = new Int2ObjectAVLTreeMap<ObjectList<Edge>>();
        var outputs = new Int2ObjectAVLTreeMap<ObjectList<Edge>>();
        var diagnostics = new ObjectArrayList<Edge>();
        for (int id : retained) {
            Edge e = byId.get(id);
            if (e == null) continue;
            if (!visible.containsKey(e.source()) || !visible.containsKey(e.target())) continue;
            switch (e.role()) {
                case INPUT -> inputs.computeIfAbsent(e.target(), k -> new ObjectArrayList<>(1)).add(e);
                case OUTPUT, REMAINDER -> outputs.computeIfAbsent(e.source(), k -> new ObjectArrayList<>(1)).add(e);
                case DIAGNOSTIC -> diagnostics.add(e);
            }
        }
        var diagnosticMaterials = new IntOpenHashSet();
        for (Edge e : diagnostics) {
            diagnosticMaterials.add(e.source());
            diagnosticMaterials.add(e.target());
        }
        var seeds = new ObjectOpenHashSet<AEKey>();
        for (Cycle cycle : graph.cycles()) seeds.addAll(cycle.minimumSeed().keySet());
        var ids = new Int2ObjectOpenHashMap<String>(visible.size());
        var nodeMap = new Object2IntOpenHashMap<String>(visible.size());
        nodeMap.defaultReturnValue(-1);
        var keyMap = new Int2ObjectAVLTreeMap<StackKey>();
        var materials = new Object2IntOpenHashMap<StackKey>();
        var steps = new Object2ObjectLinkedOpenHashMap<String, StepBuilder>();
        var rawSources = new Object2DoubleLinkedOpenHashMap<StackKey>();
        var sourceKinds = new Object2ObjectLinkedOpenHashMap<StackKey, SourceKind>();
        var directProducer = new Int2IntOpenHashMap();
        var facts = new Object2ObjectOpenHashMap<PortKey, IntList>();
        var links = new Object2ObjectOpenHashMap<LinkKey, Relation>();
        var byproducts = new ObjectArrayList<FactoryByproduct>();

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
            int producer = producers.get(m.id());
            // Folding and local inspection must never turn a shared material into
            // an exclusive producer allocation. The complete authoritative graph
            // proves uniqueness; the visible graph merely selects its relations.
            boolean simple = producer >= 0 && outputs.containsKey(m.id()) && m.stored().signum() == 0 && m.missing().signum() == 0 && m.unresolved().signum() == 0 && !seeds.contains(m.key()) && !diagnosticMaterials.contains(m.id());
            if (simple) {
                // No source allocation is invented: every input can only come from this
                // one actual producer. Terminal output remains on its native output slot.
                directProducer.put(m.id(), producer);
            } else if (producer == -1 && !diagnosticMaterials.contains(m.id())) {
                String id = FactoryPlan.sourceNodeId(key);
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
        for (var entry : outputs.int2ObjectEntrySet()) {
            StackKey key = keyMap.get(entry.getIntKey());
            for (Edge e : entry.getValue()) {
                String from = ids.get(e.target());
                StepBuilder step = steps.get(from);
                step.outputs.put(key, 1d);
                addFact(facts, new PortKey(from, false, key), e.id());
                Process pr = (Process) visible.get(e.target()).sourceNode();
                boolean secondary = e.role() == Role.REMAINDER || !pr.primaryOutput().equals(((Material) visible.get(e.source()).sourceNode()).key());
                if (secondary) byproducts.add(new FactoryByproduct(key, 1,
                        inputs.containsKey(e.source()) ? ByproductPolicy.preferRecycle : ByproductPolicy.allowSurplus, from, false));
                if (!directProducer.containsKey(e.source())) {
                    String to = ids.get(e.source());
                    addFact(facts, new PortKey(to, true, key), e.id());
                    link(steps, links, from, to, key, true, secondary, IntList.of(e.id()));
                }
            }
        }
        // Reorder only the projection's source output facts (not the native geometry algorithm).
        for (ViewNode n : visible.values()) if (n.sourceNode() instanceof Process pr) {
            StepBuilder b = steps.get(ids.get(pr.id()));
            StackKey first = null;
            for (var key : b.outputs.keySet()) if (((Material) visible.get(materials.getInt(key)).sourceNode()).key().equals(pr.primaryOutput())) {
                first = key;
                break;
            }
            if (first != null) b.outputs.getAndMoveToFirst(first);
        }
        // Consumer ports stay their exact individual records. For a uniquely produced
        // intermediate, the original production record may be referenced by several outgoing
        // routes, but this is not an allocation of its total output.
        for (var entry : inputs.int2ObjectEntrySet()) {
            int materialId = entry.getIntKey();
            StackKey key = keyMap.get(materialId);
            for (Edge e : entry.getValue()) {
                String to = ids.get(e.source());
                addFact(facts, new PortKey(to, true, key), e.id());
                if (directProducer.containsKey(materialId)) {
                    int producer = directProducer.get(materialId);
                    String from = ids.get(producer);
                    var exact = new IntArrayList();
                    for (Edge out : outputs.get(materialId)) exact.add(out.id());
                    exact.add(e.id());
                    Process pr = (Process) visible.get(producer).sourceNode();
                    boolean secondary = outputs.get(materialId).stream().allMatch(x -> x.role() == Role.REMAINDER) || !pr.primaryOutput().equals(((Material) visible.get(materialId).sourceNode()).key());
                    link(steps, links, from, to, key, true, secondary, exact);
                } else {
                    String from = ids.get(materialId);
                    addFact(facts, new PortKey(from, false, key), e.id());
                    if (steps.containsKey(from)) steps.get(from).outputs.put(key, 1d);
                    link(steps, links, from, to, key, true, false, IntList.of(e.id()));
                }
            }
        }
        // Diagnostic records are layout relations only. Their original direction and
        // DIAGNOSTIC role remain exclusive; they are never counted as material or rate.
        for (Edge e : diagnostics) {
            String from = ids.get(e.source()), to = ids.get(e.target());
            StackKey key = keyMap.get(e.target());
            steps.get(from).outputs.put(key, 1d);
            addFact(facts, new PortKey(from, false, key), e.id());
            addFact(facts, new PortKey(to, true, key), e.id());
            link(steps, links, from, to, key, false, false, IntList.of(e.id()));
        }
        var target = new Object2DoubleLinkedOpenHashMap<StackKey>(1);
        StackKey root = keyMap.get(view.rootId());
        if (root == null && visible.get(view.rootId()) != null && visible.get(view.rootId()).sourceNode() instanceof Process pr) {
            for (var e : keyMap.int2ObjectEntrySet()) if (((Material) visible.get(e.getIntKey()).sourceNode()).key().equals(pr.primaryOutput())) {
                root = e.getValue();
                break;
            }
        }
        if (root != null) target.put(root, 1d);
        var plan = new FactoryPlan(steps.values().stream().map(StepBuilder::freeze).collect(ObjectArrayList.toList()),
                rawSources, sourceKinds, target, FastUtilCollections.immutableList(byproducts));
        return new Projection(plan, nodeMap, materials, facts, links, visible, byId);
    }

    private static StackKey key(Material m) {
        var type = m.key().getType();
        Namespace group = type == AEKeyType.items() ? Namespace.ofMc("item") :
                type == AEKeyType.fluids() ? Namespace.ofMc("fluid") : Namespace.parse(type.getId().toString());
        return new StackKey(m.key().getId().toString() + "#" + m.id(), group);
    }

    private static void addFact(Object2ObjectMap<PortKey, IntList> facts, PortKey key, int id) {
        var list = facts.computeIfAbsent(key, k -> new IntArrayList());
        if (!list.contains(id)) list.add(id);
    }

    private static void link(Object2ObjectMap<String, StepBuilder> steps, Object2ObjectMap<LinkKey, Relation> links, String from, String to, StackKey key,
                             boolean flow, boolean byproduct, IntList originals) {
        StepBuilder dest = Objects.requireNonNull(steps.get(to), "Native relation target");
        dest.inputs.put(key, 1d);
        LinkKey lk = new LinkKey(from, to, key);
        Relation old = links.get(lk);
        if (old == null) {
            links.put(lk, new Relation(flow, IntList.of(originals.toIntArray())));
            dest.incoming.computeIfAbsent(key, k -> new ObjectArrayList<>(1)).add(new FlowLink(from, FactoryPlan.isSourceNodeId(from), 1, byproduct));
        } else {
            var merged = new IntArrayList(old.edgeIds);
            for (int x : originals) if (!merged.contains(x)) merged.add(x);
            links.put(lk, new Relation(flow, IntList.of(merged.toIntArray())));
        }
    }

    private static PlanLayout publish(Projection p, FactoryPortLayout.LayoutResult layout) {
        double dx = -layout.contentMinX(), dy = -layout.contentMinY();
        ObjectList<PlacedNode> cards = new ObjectArrayList<>(layout.nodes().size());
        for (var n : layout.nodes()) {
            int id = p.nodes.getInt(n.nodeId());
            if (id < 0) throw new IllegalStateException("Unknown native card " + n.nodeId());
            cards.add(new PlacedNode(p.visible.get(id), n.x() + dx, n.y() + dy, n.width(), n.height()));
        }
        ObjectList<Route> routes = new ObjectArrayList<>(layout.edges().size());
        var routeById = new Object2IntOpenHashMap<String>(layout.edges().size());
        var portRoutes = new Object2ObjectOpenHashMap<String, IntList>();

        for (var e : layout.edges()) {
            Relation ref = p.relations.get(new LinkKey(e.fromNodeId(), e.toNodeId(), e.resource()));
            if (ref == null) throw new IllegalStateException("Native route without original relation " + e.edgeId());
            int from = p.nodes.getInt(e.fromNodeId()), to = p.nodes.getInt(e.toNodeId()), id = routes.size();
            routeById.put(e.edgeId(), id);
            portRoutes.computeIfAbsent(e.fromPortId(), k -> new IntArrayList()).add(id);
            portRoutes.computeIfAbsent(e.toPortId(), k -> new IntArrayList()).add(id);
            ObjectList<Point> points = new ObjectArrayList<>(e.points().size());
            for (var a : e.points()) points.add(new Point(a.x() + dx, a.y() + dy));
            int color = layout.coloring().colorForEdge(e.edgeId(), 0xff435771);
            routes.add(new Route(id, ref.materialFlow ? to : from, ref.materialFlow ? from : to,
                    ref.materialFlow, ref.edgeIds, e.fromPortId(), e.kind().name(), color, e.loopBack(),
                    e.multiSourceTarget(), e.multiSourceCount(), points));
        }
        ObjectList<Port> ports = new ObjectArrayList<>();
        for (var n : layout.nodes()) {
            int node = p.nodes.getInt(n.nodeId());
            for (var clusters : ObjectList.of(n.inputClusters(), n.outputClusters())) {
                int row = 0;
                for (var cluster : clusters) for (var port : cluster.ports()) {
                    int material = p.materials.getInt(port.resource());
                    IntList originals = p.portFacts.getOrDefault(new PortKey(n.nodeId(), port.input(), port.resource()), IntList.of());
                    IntList connected = portRoutes.getOrDefault(port.portId(), IntList.of());
                    Point point = new Point(n.x() + port.relX() + dx, n.y() + port.relY() + dy);
                    ports.add(new Port(node, material, port.input(), row, point, originals, connected, port.connected()));
                    row++;
                }
            }
        }
        ObjectList<Junction> tees = new ObjectArrayList<>();
        for (var trunk : layout.trunks()) for (var t : trunk.tees()) tees.add(new Junction(trunk.fromPortId(),
                new Point(t.x() + dx, t.y() + dy), t.trunkDx(), t.trunkDy(), t.branchDx(), t.branchDy(),
                layout.coloring().colorForEdge(trunk.representativeEdgeId(), 0xff435771)));
        ObjectList<EdgeLabel> labels = new ObjectArrayList<>();
        for (var l : layout.labels()) if (routeById.containsKey(l.edgeId())) labels.add(new EdgeLabel(routeById.getInt(l.edgeId()),
                new Point(l.x() + dx, l.y() + dy), l.trunkLabel()));
        ObjectList<Loop> cycles = new ObjectArrayList<>();
        var members = new Int2ObjectAVLTreeMap<IntArrayList>();
        for (ViewNode n : p.visible.values()) if (n.cyclic()) members.computeIfAbsent(n.componentId(), k -> new IntArrayList()).add(n.id());
        for (var entry : members.int2ObjectEntrySet()) {
            var rr = new IntArrayList();
            for (int r = 0; r < routes.size(); r++) for (int originalId : routes.get(r).originalEdgeIds()) {
                Edge e = p.edges.get(originalId);
                if (entry.getValue().contains(e.source()) && entry.getValue().contains(e.target())) {
                    rr.add(r);
                    break;
                }
            }
            cycles.add(new Loop(entry.getValue(), rr));
        }
        Bounds bounds = new Bounds(0, 0, layout.contentMaxX() - layout.contentMinX(), layout.contentMaxY() - layout.contentMinY());
        return new PlanLayout(cards, routes, bounds, ports, tees, cycles, labels);
    }
}
