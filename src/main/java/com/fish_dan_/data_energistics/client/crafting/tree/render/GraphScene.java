package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout.Junction;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout.Port;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout.Route;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus.EdgeKind;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Role;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMaps;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

/** Shared card and wire data for rendering, hit testing and export. */
public record GraphScene(ObjectList<Card> cards, ObjectList<Net> nets, Int2ObjectMap<Card> cardById, ObjectList<Label> labels) {

    public static final int HEADER = 38, ROW = 26;
    private static final int CARD_WIDTH = 256, ICON = 16;

    public record Wire(Route route, ObjectList<Point> points, boolean returned) {

        public int color() {
            return diagnostic() ? GraphColors.DIAGNOSTIC : 0xFF000000 | route.color();
        }

        public boolean diagnostic() {
            return !route.materialFlow();
        }

        public boolean dashed() {
            return route.loopBack() || diagnostic();
        }

        public double width(boolean lit, boolean macro) {
            double normal = switch (route.kind()) {
                case material, autoLine -> lit ? 2.9 : 2.1;
                case catalyst -> lit ? 2.2 : 1.6;
                case loopBack -> lit ? 2.5 : 2;
                case cycleFeed -> lit ? 2.4 : 1.9;
                case cycleTransfer -> lit ? 2.7 : 2.1;
                case cycleOutput -> lit ? 2.6 : 2;
                case machine -> lit ? 1.9 : 1.3;
            };
            if (macro) normal = route.kind() == EdgeKind.material ? 2.4 : 1.3;
            return normal * (route.multiSourceTarget() ? (route.multiSourceCount() >= 3 ? .72 : .88) : 1);
        }

        public double terminal() {
            return route.multiSourceTarget() ? (route.multiSourceCount() >= 3 ? 4.2 : 7.4) : 8;
        }
    }

    public record Slot(Port source, AEKey key, String label, String quantity, boolean returned, boolean produced, boolean consumed, boolean diagnosticOnly, boolean primary, double iconX, double iconY, int color) {

        public int processId() {
            return source.processId();
        }

        public boolean input() {
            return source.input();
        }

        public boolean connected() {
            return source.connected();
        }

        public double x() {
            return source.point().x();
        }

        public double y() {
            return source.point().y();
        }
    }

    public record Card(PlacedNode node, AEKey key, String label, String amount, String subtitle, boolean source, boolean missing, boolean stored, int cycle, ObjectList<Slot> ports) {

        public double x() {
            return node.x();
        }

        public double y() {
            return node.y();
        }

        public double w() {
            return node.width();
        }

        public double h() {
            return node.height();
        }

        public int id() {
            return node.id();
        }

        public double iconX() {
            return x() + 7;
        }

        public double iconY() {
            return y() + (Math.min(h(), HEADER) - ICON) / 2;
        }
    }

    public record Label(int routeId, Point point, String amount, int color, boolean trunk) {}

    public record Net(ObjectList<Wire> wires, ObjectList<Junction> tees) {}

    public static AEKey key(PlacedNode node) {
        return node.viewNode().sourceNode() instanceof Material material ? material.key() : ((Process) node.viewNode().sourceNode()).primaryOutput();
    }

    private static String text(String key, Object... args) {
        return Component.translatable("gui.data_energistics.plan_tree." + key, args).getString();
    }

    private static float clearance(Route route) {
        return route.multiSourceTarget() ? (route.multiSourceCount() >= 3 ? 6.5f : 9.0f) : WireGeometry.terminalArrowClearancePx;
    }

    public static GraphScene build(CraftingPlanGraph graph, PlanLayout layout) {
        var byId = new Int2ObjectOpenHashMap<PlacedNode>(layout.nodes().size());
        for (var n : layout.nodes()) byId.put(n.id(), n);
        var original = new Int2ObjectOpenHashMap<CraftingPlanGraph.Edge>(graph.edges().size());
        for (var e : graph.edges()) original.put(e.id(), e);
        var routes = layout.edges();
        var slotsByNode = new Int2ObjectOpenHashMap<ObjectList<Slot>>();
        for (var p : layout.ports()) {
            var n = byId.get(p.processId());
            if (n == null || !(graph.node(p.materialId()) instanceof Material m)) continue;
            String amount = "";
            boolean returned = false, produced = false, consumed = false, diagnostic = false;
            int records = 0;
            for (int id : p.originalEdgeIds()) {
                var e = original.get(id);
                if (e == null) continue;
                amount = e.amount().text();
                returned |= e.role() == Role.REMAINDER;
                produced |= e.role() == Role.OUTPUT;
                consumed |= e.role() == Role.INPUT;
                diagnostic |= e.role() == Role.DIAGNOSTIC;
                records++;
            }
            if (records != 1) amount = records == 0 ? "—" : text("port_records", records);
            var roles = new ObjectArrayList<String>(4);
            if (consumed) roles.add("−");
            if (produced) roles.add("+");
            if (returned) roles.add("↩");
            if (diagnostic) roles.add("?");
            if (!roles.isEmpty()) amount = String.join("/", roles) + " " + amount;
            int color = p.routeIds().isEmpty() ? GraphColors.OUTPUT : 0xFF000000 | routes.get(p.routeIds().getInt(0)).color();
            // Real multi-origin ports are neutral. Source-specific pin colors are drawn from each exact routed end.
            if (p.routeIds().size() > 1 && p.input()) {
                for (int id : p.routeIds()) if ((0xFF000000 | routes.get(id).color()) != color) {
                    color = GraphColors.MUTED_TEXT;
                    break;
                }
            }
            double ix = p.input() ? n.x() + 9 : n.x() + n.width() - 25;
            boolean primary = produced && !p.input() && n.viewNode().sourceNode() instanceof Process process && process.primaryOutput().equals(m.key());
            slotsByNode.computeIfAbsent(n.id(), unused -> new ObjectArrayList<>()).add(new Slot(p, m.key(), m.key().getDisplayName().getString(), amount, returned, produced, consumed, diagnostic && !consumed && !produced && !returned, primary, ix, p.point().y() - 8, color));
        }
        var cycles = new Int2IntOpenHashMap();
        cycles.defaultReturnValue(-1);
        for (int i = 0; i < layout.cycles().size(); i++) for (int id : layout.cycles().get(i).nodeIds()) cycles.putIfAbsent(id, i + 1);
        var returns = ReturnAmounts.collect(graph.edges());
        ObjectList<Card> cards = new ObjectArrayList<>(layout.nodes().size());
        var map = new Int2ObjectOpenHashMap<Card>(layout.nodes().size());
        for (var n : layout.nodes()) {
            var key = key(n);
            var raw = n.viewNode().sourceNode();
            boolean material = raw instanceof Material;
            boolean source = material && n.width() < CARD_WIDTH - 1;
            String name = key.getDisplayName().getString();
            String amount = amountLine(graph, n, returns);
            String subtitle = "";
            boolean missing = raw instanceof Material m && (m.missing().signum() > 0 || m.unresolved().signum() > 0);
            boolean stored = raw instanceof Material m && m.stored().signum() > 0;
            if (raw instanceof Process p) {
                subtitle = "#" + p.stageIndex() + ":" + p.variantOrdinal();
            } else if (raw instanceof Material m) {
                if (!source) subtitle = text("reference_pool") + (stored ? " · " + text("reference_stock", m.stored().text()) : "");
                else if (stored && !missing) name = name + " · " + text("reference_stock_short");
            }
            var ports = slotsByNode.getOrDefault(n.id(), ObjectList.of());
            Card card = new Card(n, key, name, amount, subtitle, source, missing, stored, cycles.get(n.id()), FastUtilCollections.immutableList(ports));
            cards.add(card);
            map.put(n.id(), card);
        }
        // Exact original shared net chamfer rules from FactoryEdgeRenderer.geometryFor. Use actual net ID,
        // not AEKey hash, so two independent producers of the same material cannot accidentally fuse.
        Object2ObjectMap<String, ObjectList<Route>> nets = new Object2ObjectLinkedOpenHashMap<>();
        float[][] raw = new float[routes.size()][];
        var capsByNet = new Object2ObjectOpenHashMap<String, Long2FloatMap>();
        for (var t : layout.junctions()) capsByNet.computeIfAbsent(t.fromPortId(), k -> new Long2FloatOpenHashMap()).put(WireGeometry.vertexKey((float) t.point().x(), (float) t.point().y()), 0.0f);
        for (var r : routes) {
            raw[r.routeId()] = WireGeometry.simplifyOrthogonal(r.points());
            if (!r.loopBack()) nets.computeIfAbsent(r.fromPortId(), unused -> new ObjectArrayList<>()).add(r);
        }
        for (var e : nets.object2ObjectEntrySet()) if (e.getValue().size() > 1) {
            ObjectList<float[]> paths = new ObjectArrayList<>(e.getValue().size());
            float[] clear = new float[e.getValue().size()];
            for (int i = 0; i < clear.length; i++) {
                var r = e.getValue().get(i);
                paths.add(raw[r.routeId()]);
                clear[i] = clearance(r);
            }
            var caps = WireGeometry.computeNetVertexCaps(paths, clear, WireGeometry.terminalArrowClearancePx, 5.4f);
            var dst = capsByNet.computeIfAbsent(e.getKey(), k -> new Long2FloatOpenHashMap());
            for (var cap : Long2FloatMaps.fastIterable(caps)) dst.mergeFloat(cap.getLongKey(), cap.getFloatValue(), Math::min);
        }
        ObjectList<Wire> wires = new ObjectArrayList<>(routes.size());
        for (var r : routes) {
            boolean returned = false;
            for (int id : r.originalEdgeIds()) {
                var e = original.get(id);
                if (e != null && e.role() == Role.REMAINDER) returned = true;
            }
            float[] pts = WireGeometry.chamferPolylineWithVertexCaps(raw[r.routeId()], r.loopBack() ? 6.5f : 7.5f, capsByNet.getOrDefault(r.fromPortId(), Long2FloatMaps.EMPTY_MAP), clearance(r));
            var path = new ObjectArrayList<Point>(pts.length / 2);
            for (int i = 0; i + 1 < pts.length; i += 2) path.add(new Point(pts[i], pts[i + 1]));
            wires.add(new Wire(r, FastUtilCollections.immutableList(path), returned));
        }
        ObjectList<Label> labels = new ObjectArrayList<>(layout.labels().size());
        for (var label : layout.labels()) {
            var r = routes.get(label.routeId());
            ObjectList<CraftingPlanGraph.Edge> candidates = new ObjectArrayList<>();
            var ids = r.originalEdgeIds();
            if (!r.materialFlow()) continue;
            boolean shared = nets.getOrDefault(r.fromPortId(), ObjectList.of()).size() > 1;
            // Upstream geometry weights are deliberately not quantities. At a shared trunk,
            // show only a single actual produced/returned amount; otherwise leave the port rows
            // and exact complete matrix as the authoritative quantity view.
            if (label.trunkLabel() && shared) {
                for (int id : ids) {
                    var e = original.get(id);
                    if (e != null && (e.role() == Role.OUTPUT || e.role() == Role.REMAINDER)) candidates.add(e);
                }
            } else {
                for (int id : ids) {
                    var e = original.get(id);
                    if (e != null && e.role() == Role.INPUT) candidates.add(e);
                }
                if (candidates.isEmpty()) for (int id : ids) {
                    var e = original.get(id);
                    if (e != null && (e.role() == Role.OUTPUT || e.role() == Role.REMAINDER)) candidates.add(e);
                }
            }
            if (candidates.size() == 1) {
                var e = candidates.getFirst();
                String prefix = e.role() == Role.REMAINDER ? "↩ " : e.role() == Role.OUTPUT ? "+ " : "";
                labels.add(new Label(r.routeId(), label.point(), prefix + e.amount().text(), 0xFF000000 | r.color(), label.trunkLabel()));
            }
        }
        // Group once per layout. Rendering and SVG use the same source-port order and tee ownership.
        Object2ObjectMap<String, ObjectList<Wire>> runs = new Object2ObjectLinkedOpenHashMap<>();
        for (var wire : wires) runs.computeIfAbsent(wire.route().fromPortId(), unused -> new ObjectArrayList<>()).add(wire);
        Object2ObjectMap<String, ObjectList<Junction>> tees = new Object2ObjectOpenHashMap<>();
        for (var tee : layout.junctions()) tees.computeIfAbsent(tee.fromPortId(), unused -> new ObjectArrayList<>()).add(tee);
        var bundles = new ObjectArrayList<Net>(runs.size());
        for (var entry : runs.object2ObjectEntrySet()) {
            bundles.add(new Net(FastUtilCollections.immutableList(entry.getValue()), FastUtilCollections.immutableList(tees.getOrDefault(entry.getKey(), ObjectList.of()))));
        }
        return new GraphScene(FastUtilCollections.immutableList(cards), FastUtilCollections.immutableList(bundles), Int2ObjectMaps.unmodifiable(map), FastUtilCollections.immutableList(labels));
    }

    private static String amountLine(CraftingPlanGraph graph, PlacedNode node, Int2ObjectMap<ReturnAmounts.Summary> returns) {
        if (node.viewNode().sourceNode() instanceof CraftingPlanGraph.Process p) return "× " + p.executions().text();
        var m = (CraftingPlanGraph.Material) node.viewNode().sourceNode();
        String need = node.id() == graph.rootId() ? graph.header().requested().text() : m.required().text();
        if (m.missing().signum() > 0) return Component.translatable(
                "gui.data_energistics.plan_tree.card_missing", m.missing().text(), need).getString();
        if (m.unresolved().signum() > 0) return Component.translatable(
                "gui.data_energistics.plan_tree.card_unresolved", m.unresolved().text(), need).getString();
        var returned = returns.get(node.id());
        if (node.id() != graph.rootId() && returned != null && returned.replacesDemand(m)) return returned.label().getString();
        return node.id() == graph.rootId() || m.required().signum() > 0 ? need : m.crafting().text();
    }

    public static boolean macro(float scale, int visibleCount) {
        return scale < .45F || visibleCount > 250;
    }

    public static boolean detail(float scale, int visibleCount) {
        return scale >= .65F && visibleCount <= 120;
    }

    public static double portTextWidth() {
        return 82;
    }

    public static double portTextX(Card c, Slot p) {
        return p.input() ? c.x() + 30 : c.x() + 144;
    }
}
