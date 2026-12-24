package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Edge;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Comparator;

/**
 * Sparse, complete relation data. Each original displayed amount remains a distinct edge;
 * formatted values are never parsed or added. No layout-visible-node filtering.
 */
public final class CraftingPlanRelationMatrix {

    public static final int DIAGNOSTIC_COLUMN = -2;
    private final ObjectList<Material> rows;
    private final ObjectList<Process> columns;
    private final Int2ObjectMap<Int2ObjectMap<ObjectList<Edge>>> data;
    private final Int2ObjectMap<IntSet> rowByProcess;
    private final boolean diagnostic;
    private final int edgeCount;

    public CraftingPlanRelationMatrix(CraftingPlanGraph graph, IntList priority) {
        var materials = new ObjectArrayList<Material>();
        var processes = new ObjectArrayList<Process>();
        for (var node : graph.nodes()) {
            if (node instanceof Material m) materials.add(m);
            else if (node instanceof Process p) processes.add(p);
        }
        materials.sort(Comparator.<Material>comparingInt(m -> m.missing().signum() > 0 ? 0 : m.unresolved().signum() > 0 ? 1 : m.id() == graph.rootId() ? 2 : m.crafting().signum() == 0 ? 3 : 4)
                .thenComparingInt(Material::id));
        var ord = new Int2IntOpenHashMap(priority.size());
        ord.defaultReturnValue(Integer.MAX_VALUE);
        for (int i = 0; i < priority.size(); i++) ord.put(priority.getInt(i), i);
        processes.sort(Comparator.comparingInt((Process p) -> ord.get(p.id())).thenComparingInt(Process::stageIndex).thenComparingInt(Process::variantOrdinal).thenComparingInt(Process::id));
        this.rows = FastUtilCollections.immutableList(materials);
        this.columns = FastUtilCollections.immutableList(processes);
        var cells = new Int2ObjectOpenHashMap<Int2ObjectMap<ObjectList<Edge>>>(materials.size());
        var reverse = new Int2ObjectOpenHashMap<IntSet>(processes.size());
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
            cells.computeIfAbsent(row, k -> new Int2ObjectOpenHashMap<>(2)).computeIfAbsent(col, k -> new ObjectArrayList<>(1)).add(e);
            reverse.computeIfAbsent(col, k -> new IntOpenHashSet(4)).add(row);
        }
        for (var map : cells.values()) map.replaceAll((key, edges) -> FastUtilCollections.immutableList(edges));
        this.data = cells;
        this.rowByProcess = reverse;
        this.diagnostic = hasDiag;
        this.edgeCount = graph.edges().size();
    }

    public ObjectList<Material> rows() {
        return rows;
    }

    public ObjectList<Process> columns() {
        return columns;
    }

    public boolean diagnostic() {
        return diagnostic;
    }

    public ObjectList<Edge> edges(int material, int process) {
        var row = data.get(material);
        return row == null ? ObjectList.of() : row.getOrDefault(process, ObjectList.of());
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

    public IntSet columnsFor(int material) {
        var row = data.get(material);
        return row == null ? IntSets.emptySet() : IntSets.unmodifiable(row.keySet());
    }

    public IntSet rowsFor(int process) {
        var rows = rowByProcess.get(process);
        return rows == null ? IntSets.emptySet() : IntSets.unmodifiable(rows);
    }

    public int edgeCount() {
        return edgeCount;
    }
}
