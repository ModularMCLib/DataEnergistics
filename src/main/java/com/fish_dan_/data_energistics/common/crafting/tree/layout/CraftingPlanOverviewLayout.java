package com.fish_dan_.data_energistics.common.crafting.tree.layout;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.Layout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Edge;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Role;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView.ViewGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView.ViewNode;
import com.fish_dan_.data_energistics.common.crafting.tree.view.GraphComponents;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Comparator;

/** Orders the relation matrix alongside the native process chain and builds exact local views. */
public final class CraftingPlanOverviewLayout {

    public record Overview(Layout layout, IntList processOrder, Int2ObjectMap<IntList> focusByMaterial, int goalNodeId) {

        public Overview {
            processOrder = IntList.of(processOrder.toIntArray());
            var frozen = new Int2ObjectAVLTreeMap<IntList>();
            for (var entry : focusByMaterial.int2ObjectEntrySet()) {
                frozen.put(entry.getIntKey(), IntList.of(entry.getValue().toIntArray()));
            }
            focusByMaterial = Int2ObjectMaps.unmodifiable(frozen);
        }
    }

    private CraftingPlanOverviewLayout() {}

    public static Overview layout(ViewGraph graph) {
        Layout layout = CraftingPlanCirrusLayout.layout(graph);
        var ordered = new ObjectArrayList<Process>();
        for (var node : graph.source().nodes()) if (node instanceof Process process) ordered.add(process);
        ordered.sort(Comparator.comparingInt(Process::stageIndex).thenComparingInt(Process::id));
        var order = new IntArrayList(ordered.size());
        var ids = new IntOpenHashSet(ordered.size());
        layout.nodes().stream().filter(n -> n.viewNode().sourceNode() instanceof Process)
                .sorted(Comparator.comparingDouble(PlacedNode::x)
                        .thenComparingDouble(PlacedNode::y))
                .forEach(n -> {
                    if (ids.add(n.id())) order.add(n.id());
                });
        for (Process proc : ordered) if (ids.add(proc.id())) order.add(proc.id());
        // Visit only actual relations, in stable stage order, even for disconnected processes.
        Int2ObjectMap<IntList> materialsByProcess = new Int2ObjectAVLTreeMap<>();
        for (Edge edge : graph.source().edges()) {
            if (edge.role() == Role.DIAGNOSTIC) continue;
            boolean input = edge.role() == Role.INPUT;
            int process = input ? edge.source() : edge.target();
            int material = input ? edge.target() : edge.source();
            materialsByProcess.computeIfAbsent(process, unused -> new IntArrayList()).add(material);
        }
        Int2ObjectMap<IntList> focus = new Int2ObjectAVLTreeMap<>();
        for (Process process : ordered) {
            for (int material : materialsByProcess.getOrDefault(process.id(), IntList.of())) {
                IntList stages = focus.computeIfAbsent(material, unused -> new IntArrayList());
                if (stages.isEmpty() || stages.getInt(stages.size() - 1) != process.id()) stages.add(process.id());
            }
        }
        int goal = graph.rootId();
        if (layout.nodes().stream().noneMatch(n -> n.id() == graph.rootId())) {
            goal = layout.referencePorts().stream().filter(p -> !p.input() && p.materialId() == graph.rootId())
                    .mapToInt(CraftingPlanCirrusLayout.ReferencePort::processId).findFirst()
                    .orElseGet(() -> layout.nodes().isEmpty() ? graph.rootId() : layout.nodes().getLast().id());
        }
        return new Overview(layout, order, focus, goal);
    }

    /**
     * Local inspection of the actual one-hop relations (not a process-process approximation).
     * Selecting an inventory/material shows every incident stage; selecting a stage shows
     * its material ports and the stages using those materials. Touching a declared cycle
     * admits all its actual members to avoid presenting a cut cycle as an ordinary tree.
     */
    public static Layout focus(ViewGraph input, int selectedId) {
        return CraftingPlanCirrusLayout.layout(focusView(input, selectedId));
    }

    /** The exact local projection used by the native factory layout. */
    public static ViewGraph focusView(ViewGraph input, int selectedId) {
        ViewGraph full = complete(input.source());
        var byId = new Int2ObjectOpenHashMap<ViewNode>(full.nodes().size());
        for (ViewNode n : full.nodes()) byId.put(n.id(), n);
        int root = byId.containsKey(selectedId) ? selectedId : full.rootId();
        var ids = new IntOpenHashSet();
        var inputMaterials = new IntOpenHashSet();
        var outputMaterials = new IntOpenHashSet();
        ids.add(root);
        if (byId.get(root).sourceNode() instanceof Material) {
            // A selected material represents a real pool, including every producer and user.
            for (var e : full.edges()) {
                if (e.source() == root) ids.add(e.target());
                if (e.target() == root) ids.add(e.source());
            }
        } else {
            // Inspect one process, not every other user of every one of its inputs. The
            // complete matrix remains visible below with the other consumers highlighted.
            // In demand orientation: process -> material is input, material -> process is output.
            for (var e : full.edges()) {
                if (e.source() == root) inputMaterials.add(e.target());
                if (e.target() == root) outputMaterials.add(e.source());
            }
            ids.addAll(inputMaterials);
            ids.addAll(outputMaterials);
            for (var e : full.edges()) {
                if (inputMaterials.contains(e.source()) && byId.get(e.target()).sourceNode() instanceof Process)
                    ids.add(e.target()); // actual input producers
                if (outputMaterials.contains(e.target()) && byId.get(e.source()).sourceNode() instanceof Process)
                    ids.add(e.source()); // actual consumers of this stage's output
            }
        }
        var touchedCycles = new IntOpenHashSet();
        for (int id : ids) {
            ViewNode n = byId.get(id);
            if (n != null && n.cyclic()) touchedCycles.add(n.componentId());
        }
        for (ViewNode n : full.nodes()) if (touchedCycles.contains(n.componentId())) ids.add(n.id());
        // Retain actual boundary materials of an admitted cycle. Do not recursively admit
        // unrelated consumers of those additional pools.
        for (var e : full.edges()) {
            ViewNode a = byId.get(e.source()), b = byId.get(e.target());
            if (touchedCycles.contains(a.componentId()) && b.sourceNode() instanceof Material) ids.add(b.id());
            if (touchedCycles.contains(b.componentId()) && a.sourceNode() instanceof Material) ids.add(a.id());
        }
        ObjectList<ViewNode> nodes = new ObjectArrayList<>();
        ObjectList<CraftingPlanGraphView.ViewEdge> edges = new ObjectArrayList<>();
        ObjectList<IntList> groups = new ObjectArrayList<>();
        for (ViewNode v : full.nodes()) if (ids.contains(v.id())) nodes.add(v);
        for (var e : full.edges()) if (ids.contains(e.source()) && ids.contains(e.target())) edges.add(e);
        for (var group : full.components()) {
            var members = new IntArrayList(group.size());
            for (int id : group) if (ids.contains(id)) members.add(id);
            if (!members.isEmpty()) groups.add(members);
        }
        return new ViewGraph(input.source(), root, nodes, edges, groups);
    }

    /**
     * Complete identity view for local inspection, including valid stages not reachable
     * from the displayed target frontier. No alias or process embedding is introduced.
     */
    private static ViewGraph complete(CraftingPlanGraph graph) {
        var byId = new Int2ObjectAVLTreeMap<CraftingPlanGraph.Node>();
        var outgoing = new Int2ObjectAVLTreeMap<IntList>();
        for (var node : graph.nodes()) {
            byId.put(node.id(), node);
            outgoing.put(node.id(), new IntArrayList());
        }
        // Packing the two non-negative node IDs preserves the original source-then-target order.
        var grouped = new Long2ObjectAVLTreeMap<IntArrayList>();
        for (Edge edge : graph.edges()) {
            outgoing.get(edge.source()).add(edge.target());
            long pair = (long) edge.source() << 32 | edge.target();
            grouped.computeIfAbsent(pair, k -> new IntArrayList(1)).add(edge.id());
        }
        var components = GraphComponents.find(
                graph, outgoing.keySet(), outgoing);
        ObjectList<ViewNode> nodes = new ObjectArrayList<>();
        for (var entry : byId.int2ObjectEntrySet()) {
            int id = entry.getIntKey(), component = components.componentByNode().get(id);
            nodes.add(new ViewNode(id, entry.getValue(), null, component,
                    components.cyclicComponents().contains(component), false, !outgoing.get(id).isEmpty()));
        }
        ObjectList<CraftingPlanGraphView.ViewEdge> edges = new ObjectArrayList<>();
        for (var entry : grouped.long2ObjectEntrySet()) {
            int source = (int) (entry.getLongKey() >>> 32);
            int target = (int) entry.getLongKey();
            int component = components.componentByNode().get(source);
            boolean cyclic = component == components.componentByNode().get(target) && components.cyclicComponents().contains(component);
            edges.add(new CraftingPlanGraphView.ViewEdge(source, target, entry.getValue(), cyclic));
        }
        return new ViewGraph(graph, graph.rootId(), nodes, edges, components.members());
    }
}
