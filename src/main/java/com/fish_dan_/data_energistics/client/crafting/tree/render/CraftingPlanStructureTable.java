package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Role;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * LDLib2 controls + a virtual matrix surface. Work is proportional to visible cells, not M×N.
 * Material column and process header remain fixed while each axis scrolls. Every cell has the
 * original edge list for tooltips and reverse navigation.
 */
public final class CraftingPlanStructureTable extends UIElement {

    public record Selection(int materialId, int processId) {}

    private static final int ROW = 13, COL = 45, HEADER = 22, BAR = 6;
    private static final int TABLE_BG = CraftingPlanSkin.TABLE_ROW, HEAD = CraftingPlanSkin.PANEL, ALT = CraftingPlanSkin.TABLE_ALT, GRID = CraftingPlanSkin.RAIL, PLUS = 0xFF326C55, MINUS = 0xFF34495D, RETURN = 0xFF98652F, DIAG = 0xFF9A3C43, CHOSEN = 0xFFCDE7F6;
    private static final SpriteTexture SLOT = CraftingPlanSkin.entry(), VTHUMB = CraftingPlanSkin.thumb(false, true), VDISABLED = CraftingPlanSkin.thumb(false, false), HTHUMB = CraftingPlanSkin.thumb(true, true), HDISABLED = CraftingPlanSkin.thumb(true, false);
    private final TextField search = new TextField();
    private final Button scope = new Button();
    private final Button left = new Button(), right = new Button();
    private final Label count = new Label();
    private final Surface surface = new Surface();
    private final Consumer<Selection> jump;
    private @Nullable CraftingPlanGraph graph;
    private @Nullable CraftingPlanRelationMatrix model;
    private Int2ObjectMap<CraftingPlanReturnAmounts.Summary> returns = Int2ObjectMaps.emptyMap();
    private IntList order = IntList.of();
    private ObjectList<Material> visibleRows = ObjectList.of();
    private IntList visibleCols = IntList.of();
    private String query = "";
    private boolean related, missingOnly;
    private int selectedMaterial = -1, selectedProcess = -1, rowOffset, colOffset;

    private record Hit(int material, int process, boolean rowHeader, boolean colHeader) {}

    public CraftingPlanStructureTable(Consumer<Selection> jump) {
        this.jump = jump;
        addClass("plan-tree-index");
        setOverflowVisible(false);
        style(s -> s.backgroundTexture(CraftingPlanSkin.panel()));
        search.style(s -> s.backgroundTexture(CraftingPlanSkin.field(false)));
        search.addEventListener(UIEvents.FOCUS, e -> search.style(s -> s.backgroundTexture(CraftingPlanSkin.field(true))));
        search.addEventListener(UIEvents.BLUR, e -> search.style(s -> s.backgroundTexture(CraftingPlanSkin.field(false))));
        search.textFieldStyle(s -> s.fontSize(8).textColor(CraftingPlanGraphPalette.TEXT)
                .cursorColor(CraftingPlanGraphPalette.ACCENT).textShadow(false)
                .focusOverlay(new ColorBorderTexture(-1, 0xFF9AD8FF))
                .placeholder(t("matrix_search").withStyle(x -> x.withColor(CraftingPlanGraphPalette.MUTED_TEXT & 0xFFFFFF))));
        search.setTextResponder(value -> {
            query = value.strip().toLowerCase(Locale.ROOT);
            refilter(true);
        });
        for (Button b : ObjectList.of(scope, left, right)) CraftingPlanSkin.applyButton(b, CraftingPlanSkin.Family.TOOLBAR, false);
        scope.setOnClick(e -> {
            related = !related;
            refilter(true);
        });
        scope.style(s -> s.tooltips(t("matrix_scope_tip")));
        left.setText(Component.literal("◀"));
        right.setText(Component.literal("▶"));
        left.setOnClick(e -> scrollColumns(-Math.max(1, visibleColumnCount() - 1)));
        right.setOnClick(e -> scrollColumns(Math.max(1, visibleColumnCount() - 1)));
        count.textStyle(s -> s.fontSize(7).textShadow(false).textColor(CraftingPlanGraphPalette.MUTED_TEXT).adaptiveHeight(false).adaptiveWidth(false).textWrap(TextWrap.HIDE));
        addChild(search);
        addChild(scope);
        addChild(left);
        addChild(right);
        addChild(count);
        addChild(surface);
        surface.addEventListener(UIEvents.MOUSE_DOWN, e -> {
            if (e.button == 0) {
                float[] xy = surface.local(e);
                click(xy[0], xy[1]);
                e.stopPropagation();
            }
        });
        surface.addEventListener(UIEvents.MOUSE_WHEEL, e -> {
            int step = e.deltaY > 0 ? -3 : e.deltaY < 0 ? 3 : 0;
            if (e.isShiftDown() || surface.local(e)[1] < HEADER) scrollColumns(step);
            else scrollRows(step);
            e.stopPropagation();
        });
        surface.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
            // LDLib2's tooltip collection does not populate UIEvent.x/y.
            var mc = Minecraft.getInstance();
            if (mc.screen == null) return;
            var window = mc.getWindow();
            float x = (float) (mc.mouseHandler.xpos() * mc.screen.width / window.getScreenWidth());
            float y = (float) (mc.mouseHandler.ypos() * mc.screen.height / window.getScreenHeight());
            var pt = surface.getLocalMouse(x, y);
            var lines = tooltip(pt.x - surface.getPositionX(), pt.y - surface.getPositionY());
            if (!lines.isEmpty()) e.hoverTooltips = e.hoverTooltips == null ? new HoverTooltips(lines, null, null, null) : e.hoverTooltips.append(lines.toArray(Component[]::new));
        });
        refilter(true);
    }

    private static MutableComponent t(String key, Object... args) {
        return Component.translatable("gui.data_energistics.plan_tree." + key, args);
    }

    private static void at(UIElement e, float x, float y, float w, float h) {
        e.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(Math.max(1, w)).height(Math.max(1, h)));
    }

    public void resize(float width, float height) {
        float w = Math.max(1, width - 4), sw = Math.max(74, w * .46F);
        sw = Math.min(sw, Math.max(20, w - 112));
        at(search, 3, 3, sw, 16);
        at(scope, 6 + sw, 3, 55, 16);
        at(count, 63 + sw, 3, Math.max(1, w - sw - 102), 16);
        at(left, w - 37, 3, 17, 16);
        at(right, w - 19, 3, 17, 16);
        at(surface, 2, 22, w, Math.max(1, height - 24));
        clamp();
    }

    public void show(CraftingPlanGraph graph, int selected, IntList priority, boolean missing) {
        boolean rebuilt = this.graph != graph || !this.order.equals(priority);
        boolean changed = rebuilt || this.missingOnly != missing;
        this.graph = graph;
        this.missingOnly = missing;
        if (rebuilt) {
            this.order = IntLists.unmodifiable(new IntArrayList(priority));
            model = new CraftingPlanRelationMatrix(graph, priority);
            returns = CraftingPlanReturnAmounts.collect(graph.edges());
        }
        if (selected >= 0) {
            if (graph.node(selected) instanceof Material) {
                if (selectedMaterial != selected) selectedProcess = -1;
                selectedMaterial = selected;
            } else if (selectedProcess != selected) {
                selectedProcess = selected;
                selectedMaterial = -1;
            }
        }
        if (changed) refilter(true);
        else clamp();
        // A fresh graph opens the matrix at its first visible columns, not only the
        // last/root recipe before Taffy measures the viewport. Explicit selection scrolls.
    }

    public void clear() {
        graph = null;
        model = null;
        order = IntList.of();
        selectedMaterial = selectedProcess = -1;
        refilter(true);
    }

    public void select(int id) {
        if (graph == null) return;
        if (id < 0) {
            selectedMaterial = selectedProcess = -1;
        } else if (graph.node(id) instanceof Material) {
            selectedMaterial = id;
            selectedProcess = -1;
        } else {
            selectedProcess = id;
            selectedMaterial = -1;
        }
        refilter(false);
        locateSelected();
    }

    public void selectCell(int material, int process) {
        selectedMaterial = material;
        selectedProcess = process;
        refilter(false);
        locateSelected();
    }

    public void setRelated(boolean value) {
        if (related != value) {
            related = value;
            refilter(true);
            locateSelected();
        }
    }

    public int selectedMaterial() {
        return selectedMaterial;
    }

    public int selectedProcess() {
        return selectedProcess;
    }

    public int rowOffset() {
        return rowOffset;
    }

    public int columnOffset() {
        return colOffset;
    }

    public ObjectList<Material> visibleRows() {
        return visibleRows;
    }

    public IntList visibleColumns() {
        return visibleCols;
    }

    public @Nullable CraftingPlanRelationMatrix matrix() {
        return model;
    }

    public void focusSearch() {
        search.focus();
    }

    public boolean editing() {
        return search.isFocused();
    }

    public void stopEditing() {
        search.blur();
    }

    public void firstMatch() {
        if (!visibleRows.isEmpty()) {
            int m = visibleRows.getFirst().id();
            int p = visibleCols.intStream().filter(c -> c >= 0 && model != null && model.contains(m, c)).findFirst().orElse(-1);
            choose(m, p);
        } else if (!visibleCols.isEmpty() && visibleCols.getInt(0) >= 0) choose(-1, visibleCols.getInt(0));
    }

    private String searchMaterial(Material m) {
        return (m.key().getDisplayName().getString() + " " + m.key().getId()).toLowerCase(Locale.ROOT);
    }

    private String searchProcess(Process p) {
        return (p.primaryOutput().getDisplayName().getString() + " " + p.primaryOutput().getId() + " " + p.stageIndex() + ":" + p.variantOrdinal()).toLowerCase(Locale.ROOT);
    }

    private void refilter(boolean reset) {
        var m = model;
        if (m == null) {
            visibleRows = ObjectList.of();
            visibleCols = IntList.of();
        } else {
            var rows = new ObjectArrayList<Material>(m.rows().size());
            var columns = new IntArrayList(m.columns().size());
            var searchRows = new IntOpenHashSet();
            var searchCols = new IntOpenHashSet();
            if (!query.isEmpty()) {
                for (var row : m.rows()) if (searchMaterial(row).contains(query)) searchRows.add(row.id());
                for (var col : m.columns()) if (searchProcess(col).contains(query)) searchCols.add(col.id());
            }
            var searchRelatedRows = new IntOpenHashSet();
            for (int c : searchCols) searchRelatedRows.addAll(m.rowsFor(c));
            for (var row : m.rows()) {
                if (missingOnly && row.missing().signum() == 0 && row.unresolved().signum() == 0) continue;
                if (related && selectedMaterial >= 0 && selectedProcess < 0 && row.id() != selectedMaterial) continue;
                if (related && selectedProcess >= 0 && !m.incidentRow(selectedProcess, row.id())) continue;
                if (!query.isEmpty() && !searchRows.contains(row.id()) && !searchRelatedRows.contains(row.id())) continue;
                rows.add(row);
            }
            boolean all = query.isEmpty() && !related && !missingOnly;
            var relatedCols = new IntOpenHashSet();
            if (!all) for (var row : rows) relatedCols.addAll(m.columnsFor(row.id()));
            for (var col : m.columns()) {
                if (related && selectedProcess >= 0 && col.id() != selectedProcess) continue;
                if (related && selectedMaterial >= 0 && !m.incidentColumn(selectedMaterial, col.id())) continue;
                if (all || searchCols.contains(col.id()) || relatedCols.contains(col.id())) columns.add(col.id());
            }
            visibleRows = FastUtilCollections.immutableList(rows);
            if (m.diagnostic() && visibleRows.stream().anyMatch(row -> m.contains(row.id(), CraftingPlanRelationMatrix.DIAGNOSTIC_COLUMN))) columns.add(CraftingPlanRelationMatrix.DIAGNOSTIC_COLUMN);
            visibleCols = IntList.of(columns.toIntArray());
        }
        if (reset) {
            rowOffset = colOffset = 0;
        }
        scope.setText(t(related ? "matrix_related" : "matrix_all"));
        count.setText(t("matrix_count", visibleRows.size(), visibleCols.size()));
        clamp();
    }

    private int frozen() {
        return Math.max(96, Math.min(140, (int) surface.getSizeWidth() / 3));
    }

    private int visibleRowCount() {
        return Math.max(1, ((int) surface.getSizeHeight() - HEADER - BAR) / ROW);
    }

    private int visibleColumnCount() {
        return Math.max(1, ((int) surface.getSizeWidth() - frozen() - BAR) / COL);
    }

    private void clamp() {
        rowOffset = Math.clamp(rowOffset, 0, Math.max(0, visibleRows.size() - visibleRowCount()));
        int end = Math.max(0, visibleCols.size() - visibleColumnCount());
        colOffset = Math.clamp(colOffset, 0, end);
        boolean back = colOffset > 0, next = colOffset < end;
        if (left.isActive() != back) left.setActive(back);
        if (right.isActive() != next) right.setActive(next);
        CraftingPlanSkin.applyButton(left, CraftingPlanSkin.Family.TOOLBAR, false);
        CraftingPlanSkin.applyButton(right, CraftingPlanSkin.Family.TOOLBAR, false);
        CraftingPlanSkin.applyButton(scope, CraftingPlanSkin.Family.TOOLBAR, related);
    }

    public void scrollRows(int delta) {
        rowOffset += delta;
        clamp();
    }

    public void scrollColumns(int delta) {
        colOffset += delta;
        clamp();
    }

    private void locateSelected() {
        for (int i = 0; i < visibleRows.size(); i++) if (visibleRows.get(i).id() == selectedMaterial) {
            if (i < rowOffset) rowOffset = i;
            else if (i >= rowOffset + visibleRowCount()) rowOffset = i - visibleRowCount() + 1;
            break;
        }
        int ci = visibleCols.indexOf(selectedProcess);
        if (ci >= 0) {
            if (ci < colOffset) colOffset = ci;
            else if (ci >= colOffset + visibleColumnCount()) colOffset = ci - visibleColumnCount() + 1;
        }
        clamp();
    }

    private @Nullable Hit hit(float x, float y) {
        int w = (int) surface.getSizeWidth(), h = (int) surface.getSizeHeight();
        if (x < 0 || y < 0 || x >= w - BAR || y >= h - BAR) return null;
        int row = (int) ((y - HEADER) / ROW) + rowOffset, col = (int) ((x - frozen()) / COL) + colOffset;
        boolean rh = x < frozen(), ch = y < HEADER;
        if (rh && ch) return null;
        if (ch) return col < visibleCols.size() ? new Hit(-1, visibleCols.getInt(col), false, true) : null;
        if (row >= visibleRows.size()) return null;
        int mat = visibleRows.get(row).id();
        if (rh) return new Hit(mat, -1, true, false);
        return col < visibleCols.size() ? new Hit(mat, visibleCols.getInt(col), false, false) : null;
    }

    private void click(float x, float y) {
        int w = (int) surface.getSizeWidth(), h = (int) surface.getSizeHeight();
        if (x >= w - BAR && y >= HEADER && y < h - BAR) {
            rowOffset = (int) Math.round((y - HEADER) / (h - HEADER - BAR) * Math.max(0, visibleRows.size() - visibleRowCount()));
            clamp();
            return;
        }
        if (y >= h - BAR && x >= frozen() && x < w - BAR) {
            colOffset = (int) Math.round((x - frozen()) / (w - frozen() - BAR) * Math.max(0, visibleCols.size() - visibleColumnCount()));
            clamp();
            return;
        }
        Hit h0 = hit(x, y);
        if (h0 == null || model == null) return;
        if (h0.rowHeader() || h0.colHeader() || model.contains(h0.material(), h0.process())) choose(h0.material(), h0.process());
    }

    private void choose(int material, int process) {
        selectedMaterial = material;
        selectedProcess = process;
        refilter(false);
        jump.accept(new Selection(material, process));
    }

    private ObjectList<Component> tooltip(float x, float y) {
        Hit h = hit(x, y);
        if (h == null || graph == null || model == null) return ObjectList.of();
        var out = new ObjectArrayList<Component>();
        if (h.material() >= 0) {
            var m = (Material) graph.node(h.material());
            out.add(m.key().getDisplayName());
            out.add(t("material_amounts", m.required().text(), m.stored().text(), m.crafting().text(), m.missing().text(), m.unresolved().text()));
        }
        if (h.process() >= 0) {
            var p = (Process) graph.node(h.process());
            out.add(p.primaryOutput().getDisplayName());
            out.add(t("process_details", p.stageIndex(), p.variantOrdinal()));
            out.add(t("executions", p.executions().text()));
        }
        if (h.material() >= 0 && h.process() != -1) for (var e : model.edges(h.material(), h.process())) out.add(t("matrix_edge", t("role." + e.role().name().toLowerCase(Locale.ROOT)), e.amount().text(), "#" + e.id()));
        return FastUtilCollections.immutableList(out);
    }

    public float[] cellCenter(int rowIndex, int colIndex) {
        return surface.world(frozen() + (colIndex - colOffset + .5F) * COL, HEADER + (rowIndex - rowOffset + .5F) * ROW);
    }

    public float[] materialCenter(int rowIndex) {
        return surface.world(frozen() / 2F, HEADER + (rowIndex - rowOffset + .5F) * ROW);
    }

    private static String displayCell(ObjectList<CraftingPlanGraph.Edge> es) {
        if (es.isEmpty()) return "";
        if (es.size() != 1) return t("matrix_many", es.size()).getString();
        var e = es.getFirst();
        return switch (e.role()) {
            case INPUT -> "−";
            case OUTPUT -> "+";
            case REMAINDER -> "↩";
            case DIAGNOSTIC -> "?";
        } + e.amount().text();
    }

    private static int cellColor(ObjectList<CraftingPlanGraph.Edge> es) {
        return es.size() != 1 ? CraftingPlanGraphPalette.TEXT : switch (es.getFirst().role()) {
            case INPUT -> MINUS;
            case OUTPUT -> PLUS;
            case REMAINDER -> RETURN;
            case DIAGNOSTIC -> DIAG;
        };
    }

    private static void text(GuiGraphics g, String value, int x, int y, int width, int color, float scale) {
        if (width <= 2 || value.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        String s = font.plainSubstrByWidth(value, Math.max(0, (int) (width / scale)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void icon(GuiGraphics g, AEKey key, int x, int y, int size) {
        SLOT.draw(g, 0, 0, x - 1, y - 1, size + 2, size + 2, 0);
        // AE2 blits fluids immediately. Submit the recessed slot first so it cannot cover the fluid.
        g.flush();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16F, size / 16F, 1);
        AEKeyRendering.drawInGui(Minecraft.getInstance(), g, 0, 0, key);
        g.pose().popPose();
    }

    private class Surface extends UIElement {

        float[] local(UIEvent e) {
            var p = getLocalMouse(e.x, e.y);
            return new float[] { p.x - getPositionX(), p.y - getPositionY() };
        }

        float[] world(float x, float y) {
            var p = localToWorld(new Vector2f(getPositionX() + x, getPositionY() + y));
            return new float[] { p.x, p.y };
        }

        @Override
        public void drawBackgroundAdditional(GUIContext context) {
            clamp(); // A newly resized LDLib2 surface may have measured since show()/resize().
            var g = context.graphics;
            int ox = Math.round(getPositionX()), oy = Math.round(getPositionY()), w = (int) getSizeWidth(), h = (int) getSizeHeight(), f = frozen();
            if (w <= BAR || h <= HEADER + BAR) return;
            g.fill(ox, oy, ox + w, oy + h, TABLE_BG);
            g.fill(ox, oy, ox + w - BAR, oy + HEADER, HEAD);
            g.fill(ox, oy, ox + w - BAR, oy + 1, CraftingPlanSkin.RIM);
            g.fill(ox, oy + HEADER - 1, ox + w - BAR, oy + HEADER, CraftingPlanSkin.SHADOW);
            text(g, t("matrix_material").getString(), ox + 3, oy + 8, f - 32, CraftingPlanGraphPalette.TEXT, .8F);
            text(g, t("matrix_need").getString(), ox + f - 29, oy + 8, 28, CraftingPlanGraphPalette.MUTED_TEXT, .7F);
            var m = model;
            if (m == null || graph == null) return;
            int cmax = Math.min(visibleCols.size(), colOffset + visibleColumnCount()), rmax = Math.min(visibleRows.size(), rowOffset + visibleRowCount());
            // Render viewport cells only. Headers are pinned independently in both axes.
            for (int c = colOffset; c < cmax; c++) {
                int id = visibleCols.getInt(c), x = ox + f + (c - colOffset) * COL, xe = Math.min(ox + w - BAR, x + COL);
                if (x >= xe) break;
                if (id == selectedProcess) {
                    g.fill(x, oy, xe, oy + HEADER, CHOSEN);
                    g.fill(x, oy, xe, oy + 1, CraftingPlanSkin.SELECTED_RIM);
                }
                g.fill(x, oy + HEADER - 1, xe, oy + HEADER, CraftingPlanSkin.SHADOW);
                if (id >= 0) {
                    Process p = (Process) graph.node(id);
                    icon(g, p.primaryOutput(), x + 2, oy + 3, 12);
                    text(g, "#" + p.stageIndex() + ":" + p.variantOrdinal(), x + 15, oy + 4, xe - x - 15, CraftingPlanGraphPalette.TEXT, .72F);
                    text(g, "×" + p.executions().text(), x + 15, oy + 13, xe - x - 16, CraftingPlanGraphPalette.MUTED_TEXT, .65F);
                } else text(g, t("matrix_diagnostic").getString(), x + 3, oy + 8, xe - x - 4, DIAG, .75F);
                g.fill(x, oy, x + 1, oy + h - BAR, GRID);
            }
            for (int r = rowOffset; r < rmax; r++) {
                Material row = visibleRows.get(r);
                int y = oy + HEADER + (r - rowOffset) * ROW, ye = Math.min(oy + h - BAR, y + ROW);
                if (y + 11 > ye) break;
                boolean rowSel = row.id() == selectedMaterial;
                g.fill(ox, y, ox + w - BAR, ye, rowSel ? CHOSEN : (r % 2 == 0 ? TABLE_BG : ALT));
                icon(g, row.key(), ox + 2, y + 2, 9);
                int color = row.missing().signum() > 0 || row.unresolved().signum() > 0 ? DIAG : CraftingPlanGraphPalette.TEXT;
                text(g, (row.missing().signum() > 0 ? "! " : row.unresolved().signum() > 0 ? "? " : "") + row.key().getDisplayName().getString(), ox + 13, y + 3, f - 47, color, .74F);
                var ret = returns.get(row.id());
                String qty = row.missing().signum() > 0 ? t("matrix_short", row.missing().text()).getString() : row.unresolved().signum() > 0 ? "?" + row.unresolved().text() :
                        ret != null && ret.replacesDemand(row) ? ret.label().getString() : row.required().text();
                text(g, qty, ox + f - 34, y + 3, 33, color, .72F);
                g.fill(ox + f - 1, y, ox + f, ye, GRID);
                for (int c = colOffset; c < cmax; c++) {
                    int p = visibleCols.getInt(c), x = ox + f + (c - colOffset) * COL, xe = Math.min(ox + w - BAR, x + COL);
                    if (x >= xe) break;
                    var es = m.edges(row.id(), p);
                    if (p == selectedProcess) g.fill(x, y, xe, ye, rowSel ? 0xFFB4D8E9 : CHOSEN);
                    else if (!es.isEmpty() && es.size() == 1 && es.getFirst().role() == Role.OUTPUT) g.fill(x + 1, y + 2, xe, ye - 1, 0xFFDDEBE1);
                    else if (!es.isEmpty() && es.size() == 1 && es.getFirst().role() == Role.REMAINDER) g.fill(x + 1, y + 2, xe, ye - 1, 0xFFF1E7D6);
                    if (!es.isEmpty()) text(g, displayCell(es), x + 3, y + 3, xe - x - 4, cellColor(es), .75F);
                    g.fill(x, y, x + 1, ye, GRID);
                }
            }
            if (visibleRows.isEmpty()) text(g, t("matrix_empty").getString(), ox + f + 6, oy + HEADER + 6, w - f - 10, CraftingPlanGraphPalette.MUTED_TEXT, .8F);
            // Visible scroll tracks and proportional thumbs; click track to jump, shift-wheel horizontal.
            g.fill(ox + w - BAR, oy + HEADER, ox + w, oy + h - BAR, CraftingPlanSkin.RAIL);
            g.fill(ox + w - BAR, oy + HEADER, ox + w - BAR + 1, oy + h - BAR, CraftingPlanSkin.SHADOW);
            g.fill(ox + w - 1, oy + HEADER, ox + w, oy + h - BAR, CraftingPlanSkin.RIM);
            int vh = h - HEADER - BAR;
            int vhThumb = Math.max(6, Math.min(vh, vh * visibleRowCount() / Math.max(1, visibleRows.size())));
            int vy = oy + HEADER + Math.max(0, vh - vhThumb) * rowOffset / Math.max(1, visibleRows.size() - visibleRowCount());
            (visibleRows.size() > visibleRowCount() ? VTHUMB : VDISABLED).draw(g, 0, 0, ox + w - BAR, vy, BAR, vhThumb, 0);
            g.fill(ox + f, oy + h - BAR, ox + w - BAR, oy + h, CraftingPlanSkin.RAIL);
            g.fill(ox + f, oy + h - BAR, ox + w - BAR, oy + h - BAR + 1, CraftingPlanSkin.SHADOW);
            g.fill(ox + f, oy + h - 1, ox + w - BAR, oy + h, CraftingPlanSkin.RIM);
            int hw = Math.max(1, w - f - BAR), hwThumb = Math.max(6, Math.min(hw, hw * visibleColumnCount() / Math.max(1, visibleCols.size())));
            int hx = ox + f + Math.max(0, hw - hwThumb) * colOffset / Math.max(1, visibleCols.size() - visibleColumnCount());
            (visibleCols.size() > visibleColumnCount() ? HTHUMB : HDISABLED).draw(g, 0, 0, hx, oy + h - BAR, hwThumb, BAR, 0);
        }
    }
}
