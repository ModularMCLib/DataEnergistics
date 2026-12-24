package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Edge;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sparse, complete relation data. Each original displayed amount remains a distinct edge;
 * formatted values are never parsed or added. No layout-visible-node filtering.
 */
public final class CraftingPlanRelationMatrix {

    public static final int DIAGNOSTIC_COLUMN = -2;
    private final List<Material> rows;
    private final List<Process> columns;
    private final Map<Integer, Map<Integer, List<Edge>>> data;
    private final Map<Integer, IntOpenHashSet> rowByProcess;
    private final boolean diagnostic;

    public CraftingPlanRelationMatrix(CraftingPlanGraph graph, IntList priority) {
        var materials = new ArrayList<Material>();
        var processes = new ArrayList<Process>();
        for (var node : graph.nodes()) {
            if (node instanceof Material m) materials.add(m);
            else if (node instanceof Process p) processes.add(p);
        }
        materials.sort(Comparator.<Material>comparingInt(m -> m.missing().signum() > 0 ? 0 : m.unresolved().signum() > 0 ? 1 : m.id() == graph.rootId() ? 2 : m.crafting().signum() == 0 ? 3 : 4)
                .thenComparingInt(Material::id));
        var ord = new Int2IntOpenHashMap();
        ord.defaultReturnValue(Integer.MAX_VALUE);
        for (int i = 0; i < priority.size(); i++) ord.put(priority.getInt(i), i);
        processes.sort(Comparator.comparingInt((Process p) -> ord.get(p.id())).thenComparingInt(Process::stageIndex).thenComparingInt(Process::variantOrdinal).thenComparingInt(Process::id));
        this.rows = List.copyOf(materials);
        this.columns = List.copyOf(processes);
        var cells = new Int2ObjectOpenHashMap<Map<Integer, List<Edge>>>();
        var reverse = new Int2ObjectOpenHashMap<IntOpenHashSet>();
        boolean hasDiag = false;
        for (var e : graph.edges()) {
            int row, col;
            switch (e.role()) {
                case INPUT -> {
                    row = e.target();
                    col = e.source();
                }
                case OUTPUT, REMAINDER -> {
                    row = e.source();
                    col = e.target();
                }
                case DIAGNOSTIC -> {
                    row = e.target();
                    col = DIAGNOSTIC_COLUMN;
                    hasDiag = true;
                }
                default -> throw new IllegalStateException();
            }
            cells.computeIfAbsent(row, k -> new Int2ObjectOpenHashMap<>()).computeIfAbsent(col, k -> new ArrayList<>()).add(e);
            reverse.computeIfAbsent(col, k -> new IntOpenHashSet()).add(row);
        }
        for (var map : cells.values()) map.replaceAll((key, edges) -> List.copyOf(edges));
        this.data = cells;
        this.rowByProcess = reverse;
        this.diagnostic = hasDiag;
    }

    public List<Material> rows() {
        return rows;
    }

    public List<Process> columns() {
        return columns;
    }

    public boolean diagnostic() {
        return diagnostic;
    }

    public List<Edge> edges(int material, int process) {
        return data.getOrDefault(material, Map.of()).getOrDefault(process, List.of());
    }

    public boolean contains(int material, int process) {
        return !edges(material, process).isEmpty();
    }

    public boolean incidentColumn(int material, int process) {
        return contains(material, process);
    }

    public boolean incidentRow(int process, int material) {
        var s = rowByProcess.get(process);
        return s != null && s.contains(material);
    }

    public Set<Integer> columnsFor(int material) {
        return Collections.unmodifiableSet(data.getOrDefault(material, Map.of()).keySet());
    }

    public IntSet rowsFor(int process) {
        var rows = rowByProcess.get(process);
        return rows == null ? IntSets.emptySet() : IntSets.unmodifiable(rows);
    }

    public int edgeCount() {
        return data.values().stream().flatMap(m -> m.values().stream()).mapToInt(List::size).sum();
    }
}
