package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;
import appeng.core.localization.GuiText;

import net.minecraft.ChatFormatting;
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
public final class RelationTable extends UIElement {

    public record Selection(int materialId, int processId) {}

    private static final int ROW = 14, MIN_COLUMN = 76, MAX_COLUMN = 112, HEADER = 23, BAR = 5;
    private static final int TABLE_BG = PlanSkin.TABLE_ROW, HEAD = PlanSkin.PANEL, ALT = PlanSkin.TABLE_ALT;
    private static final int GRID = 0xFFBFC1CE, PLUS = 0xFF326C55, MINUS = 0xFF34495D, RETURN = 0xFF98652F, DIAG = 0xFF9A3C43, CHOSEN = 0xFFD0E4F0;
    private static final SpriteTexture VTHUMB = PlanSkin.thumb(false), HTHUMB = PlanSkin.thumb(true);
    private final TextField search = new TextField();
    private final Button scope = new Button();
    private final Button left = new Button(), right = new Button();
    private final Label count = new Label();
    private final Surface surface = new Surface();
    private final Consumer<Selection> jump;
    private @Nullable CraftingPlanGraph graph;
    private @Nullable RelationMatrix model;
    private Int2ObjectMap<ReturnAmounts.Summary> returns = Int2ObjectMaps.emptyMap();
    private IntList order = IntList.of();
    private ObjectList<Material> visibleRows = ObjectList.of();
    private IntList visibleCols = IntList.of();
    private String query = "";
    private boolean related, missingOnly;
    private int selectedMaterial = -1, selectedProcess = -1, rowOffset, colOffset;

    private record Hit(int material, int process, boolean rowHeader, boolean colHeader) {}

    private record Viewport(int right, int bottom, int frozen, int columnWidth, int rows, int columns,
                            boolean verticalScroll, boolean horizontalScroll) {}

    public RelationTable(Consumer<Selection> jump) {
        this.jump = jump;
        addClass("plan-tree-index");
        setOverflowVisible(false);
        style(s -> s.backgroundTexture(PlanSkin.panel()));
        search.style(s -> s.backgroundTexture(PlanSkin.field(false)));
        search.addEventListener(UIEvents.FOCUS, e -> search.style(s -> s.backgroundTexture(PlanSkin.field(true))));
        search.addEventListener(UIEvents.BLUR, e -> search.style(s -> s.backgroundTexture(PlanSkin.field(false))));
        search.textFieldStyle(s -> s.fontSize(8).textColor(GraphColors.TEXT)
                .cursorColor(GraphColors.ACCENT).textShadow(false)
                .focusOverlay(new ColorBorderTexture(-1, 0xFF9AD8FF))
                .placeholder(t("matrix_search").withStyle(x -> x.withColor(GraphColors.MUTED_TEXT & 0xFFFFFF))));
        search.setTextResponder(value -> {
            query = value.strip().toLowerCase(Locale.ROOT);
            refilter(true);
        });
        for (Button b : ObjectList.of(scope, left, right)) PlanSkin.applyButton(b, PlanSkin.Family.TOOLBAR, false);
        scope.setOnClick(e -> {
            related = !related;
            refilter(true);
        });
        scope.style(s -> s.tooltips(t("matrix_scope_tip"), t("matrix_scroll_tip"), t("matrix_locate_tip")));
        left.setText(Component.literal("◀"));
        right.setText(Component.literal("▶"));
        left.setOnClick(e -> scrollColumns(-Math.max(1, viewport().columns() - 1)));
        right.setOnClick(e -> scrollColumns(Math.max(1, viewport().columns() - 1)));
        count.textStyle(s -> s.fontSize(7).textShadow(false).textColor(GraphColors.MUTED_TEXT)
                .adaptiveHeight(false).adaptiveWidth(false).textWrap(TextWrap.HIDE).textAlignVertical(Vertical.CENTER));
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
        float w = Math.max(1, width - 4), countAndArrows = 102;
        float sw = Math.clamp(w * .46F, 20, Math.max(20, w - countAndArrows - 58));
        at(search, 3, 3, sw, 16);
        at(scope, 6 + sw, 3, 55, 16);
        at(count, 63 + sw, 3, Math.max(1, w - sw - countAndArrows), 16);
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
            model = new RelationMatrix(graph, priority);
            returns = ReturnAmounts.collect(graph.edges());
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

    public @Nullable RelationMatrix matrix() {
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
            if (m.diagnostic() && visibleRows.stream().anyMatch(row -> m.contains(row.id(), RelationMatrix.DIAGNOSTIC_COLUMN))) columns.add(RelationMatrix.DIAGNOSTIC_COLUMN);
            visibleCols = IntList.of(columns.toIntArray());
        }
        if (reset) {
            rowOffset = colOffset = 0;
        }
        scope.setText(t(related ? "matrix_related" : "matrix_all"));
        count.setText(t("matrix_count", visibleRows.size(), visibleCols.size()));
        clamp();
    }

    private Viewport viewport() {
        int width = (int) surface.getSizeWidth(), height = (int) surface.getSizeHeight();
        int frozen = Math.min(width / 2, Math.clamp(width / 3, 92, 144));
        int columnSpace = width - frozen, rowSpace = height - HEADER;
        boolean horizontal = visibleCols.size() > Math.max(1, columnSpace / MIN_COLUMN);
        boolean vertical = visibleRows.size() > Math.max(1, (rowSpace - (horizontal ? BAR : 0)) / ROW);
        if (vertical && !horizontal) {
            horizontal = visibleCols.size() > Math.max(1, (columnSpace - BAR) / MIN_COLUMN);
        }
        int right = width - (vertical ? BAR : 0), bottom = height - (horizontal ? BAR : 0);
        int available = Math.max(1, right - frozen);
        int column = Math.min(available, Math.clamp(available / Math.max(1, visibleCols.size()), MIN_COLUMN, MAX_COLUMN));
        return new Viewport(right, bottom, frozen, column, Math.max(1, (bottom - HEADER) / ROW),
                Math.max(1, available / column), vertical, horizontal);
    }

    private void clamp() {
        clamp(viewport());
    }

    private void clamp(Viewport view) {
        rowOffset = Math.clamp(rowOffset, 0, Math.max(0, visibleRows.size() - view.rows()));
        int end = Math.max(0, visibleCols.size() - view.columns());
        colOffset = Math.clamp(colOffset, 0, end);
        if (left.isDisplayed() != view.horizontalScroll()) {
            left.setDisplay(view.horizontalScroll());
            right.setDisplay(view.horizontalScroll());
        }
        boolean back = colOffset > 0, next = colOffset < end;
        if (left.isActive() != back) left.setActive(back);
        if (right.isActive() != next) right.setActive(next);
        PlanSkin.applyButton(left, PlanSkin.Family.TOOLBAR, false);
        PlanSkin.applyButton(right, PlanSkin.Family.TOOLBAR, false);
        PlanSkin.applyButton(scope, PlanSkin.Family.TOOLBAR, related);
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
        var view = viewport();
        for (int i = 0; i < visibleRows.size(); i++) if (visibleRows.get(i).id() == selectedMaterial) {
            if (i < rowOffset) rowOffset = i;
            else if (i >= rowOffset + view.rows()) rowOffset = i - view.rows() + 1;
            break;
        }
        int ci = visibleCols.indexOf(selectedProcess);
        if (ci >= 0) {
            if (ci < colOffset) colOffset = ci;
            else if (ci >= colOffset + view.columns()) colOffset = ci - view.columns() + 1;
        }
        clamp(view);
    }

    private @Nullable Hit hit(float x, float y) {
        var view = viewport();
        if (x < 0 || y < 0 || x >= view.right() || y >= view.bottom()) return null;
        boolean rh = x < view.frozen(), ch = y < HEADER;
        if (rh && ch) return null;
        int row = (int) ((y - HEADER) / ROW), col = (int) ((x - view.frozen()) / view.columnWidth());
        boolean hasColumn = col < view.columns() && col + colOffset < visibleCols.size();
        if (ch) return hasColumn ? new Hit(-1, visibleCols.getInt(col + colOffset), false, true) : null;
        if (row >= view.rows() || row + rowOffset >= visibleRows.size() || HEADER + row * ROW + 12 > view.bottom()) return null;
        int mat = visibleRows.get(row + rowOffset).id();
        if (rh) return new Hit(mat, -1, true, false);
        return hasColumn ? new Hit(mat, visibleCols.getInt(col + colOffset), false, false) : null;
    }

    private void click(float x, float y) {
        var view = viewport();
        if (view.verticalScroll() && x >= view.right() && y >= HEADER && y < view.bottom()) {
            rowOffset = scrollPosition(y - HEADER, view.bottom() - HEADER, view.rows(), visibleRows.size());
            clamp(view);
            return;
        }
        if (view.horizontalScroll() && y >= view.bottom() && x >= view.frozen() && x < view.right()) {
            colOffset = scrollPosition(x - view.frozen(), view.right() - view.frozen(), view.columns(), visibleCols.size());
            clamp(view);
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
            out.add(t("material_required", m.required().text()).withStyle(ChatFormatting.GRAY));
            if (m.stored().signum() > 0) out.add(GuiText.FromStorage.text(m.stored().text()).withStyle(ChatFormatting.GRAY));
            if (m.crafting().signum() > 0) out.add(GuiText.ToCraft.text(m.crafting().text()).withStyle(ChatFormatting.GRAY));
            if (m.missing().signum() > 0) out.add(GuiText.Missing.text(m.missing().text()).withStyle(ChatFormatting.RED));
            if (m.unresolved().signum() > 0) {
                out.add(Component.translatable("gui.data_energistics.trinity_planning.cycle.unresolved_demand", m.unresolved().text())
                        .withStyle(ChatFormatting.YELLOW));
            }
            var returned = returns.get(m.id());
            if (returned != null) out.add(returned.label());
        }
        if (h.process() >= 0) {
            var p = (Process) graph.node(h.process());
            out.add(t("matrix_step", p.primaryOutput().getDisplayName()));
            out.add(t("process_details", p.stageIndex(), p.variantOrdinal()).withStyle(ChatFormatting.GRAY));
            out.add(t("executions", p.executions().text()).withStyle(ChatFormatting.GRAY));
        } else if (h.colHeader()) {
            out.add(t("matrix_diagnostic"));
        }
        if (h.material() >= 0 && h.process() != -1) for (var e : model.edges(h.material(), h.process())) out.add(t("matrix_edge", t("role." + e.role().name().toLowerCase(Locale.ROOT)), e.amount().text(), "#" + e.id()));
        return out;
    }

    public float[] cellCenter(int rowIndex, int colIndex) {
        var view = viewport();
        return surface.world(view.frozen() + (colIndex - colOffset + .5F) * view.columnWidth(), HEADER + (rowIndex - rowOffset + .5F) * ROW);
    }

    public float[] materialCenter(int rowIndex) {
        return surface.world(viewport().frozen() / 2F, HEADER + (rowIndex - rowOffset + .5F) * ROW);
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
        return es.size() != 1 ? GraphColors.TEXT : switch (es.getFirst().role()) {
            case INPUT -> MINUS;
            case OUTPUT -> PLUS;
            case REMAINDER -> RETURN;
            case DIAGNOSTIC -> DIAG;
        };
    }

    private static void text(GuiGraphics g, String value, int x, int y, int width, int color, float scale) {
        text(g, value, x, y, width, color, scale, false);
    }

    private static void text(GuiGraphics g, String value, int x, int y, int width, int color, float scale, boolean rightAligned) {
        if (width <= 2 || value.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        int fullWidth = font.width(value);
        if (rightAligned && fullWidth * scale > width) scale = Math.max(.58F, width / (float) fullWidth);
        String s = CardStyle.fitText(font, value, fullWidth, width, scale);
        g.pose().pushPose();
        g.pose().translate(rightAligned ? x + width - font.width(s) * scale : x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void icon(GuiGraphics g, AEKey key, int x, int y, int size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16F, size / 16F, 1);
        AEKeyRendering.drawInGui(Minecraft.getInstance(), g, 0, 0, key);
        g.pose().popPose();
    }

    private static int thumbLength(int track, int visible, int total) {
        return Math.min(track, Math.max(9, Math.round(track * ((float) visible / total))));
    }

    private static int scrollPosition(float point, int track, int visible, int total) {
        int thumb = thumbLength(track, visible, total);
        return Math.round(Math.clamp((point - thumb / 2F) / Math.max(1, track - thumb), 0, 1) * (total - visible));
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
            var g = context.graphics;
            int ox = Math.round(getPositionX()), oy = Math.round(getPositionY());
            var view = viewport();
            clamp(view);
            if (view.right() <= 16 || view.bottom() <= HEADER) return;
            int f = view.frozen(), column = view.columnWidth(), headerBottom = oy + HEADER;
            int right = ox + view.right(), bottom = oy + view.bottom();
            int cmax = Math.min(visibleCols.size(), colOffset + view.columns());
            int rmax = Math.min(visibleRows.size(), rowOffset + view.rows());
            int dataRight = ox + f + (cmax - colOffset) * column;
            int dataBottom = Math.min(bottom, headerBottom + (rmax - rowOffset) * ROW);
            g.fill(ox, oy, ox + (int) getSizeWidth(), oy + (int) getSizeHeight(), TABLE_BG);
            g.fill(ox, oy, right, headerBottom, HEAD);
            int selectedColumnX = -1;
            for (int c = colOffset; c < cmax; c++) {
                int x = ox + f + (c - colOffset) * column;
                if (visibleCols.getInt(c) == selectedProcess) {
                    selectedColumnX = x;
                    g.fill(x + 1, oy + 1, x + column, headerBottom, CHOSEN);
                    g.fill(x + 1, oy, x + column, oy + 1, GraphColors.ACCENT);
                }
            }
            for (int r = rowOffset; r < rmax; r++) {
                int y = headerBottom + (r - rowOffset) * ROW, end = Math.min(bottom, y + ROW);
                if (r % 2 != 0) g.fill(ox, y, dataRight, end, ALT);
                if (visibleRows.get(r).id() == selectedMaterial) {
                    if (selectedColumnX < 0) g.fill(ox, y, ox + f, end, CHOSEN);
                    else g.fill(selectedColumnX + 1, y, selectedColumnX + column, end, CHOSEN);
                }
            }
            g.fill(ox, headerBottom - 1, right, headerBottom, PlanSkin.SHADOW);
            for (int c = colOffset; c < cmax; c++) {
                int x = ox + f + (c - colOffset) * column;
                g.fill(x, oy + 1, x + 1, dataBottom, GRID);
            }
            if (dataRight < right) g.fill(dataRight, oy + 1, dataRight + 1, dataBottom, GRID);
            if (view.verticalScroll()) {
                int track = view.bottom() - HEADER;
                int thumb = thumbLength(track, view.rows(), visibleRows.size());
                int y = headerBottom + (track - thumb) * rowOffset / (visibleRows.size() - view.rows());
                g.fill(right + 1, headerBottom, right + BAR, bottom, ALT);
                VTHUMB.draw(g, 0, 0, right + 1, y, BAR - 1, thumb, 0);
            }
            if (view.horizontalScroll()) {
                int track = view.right() - f;
                int thumb = thumbLength(track, view.columns(), visibleCols.size());
                int x = ox + f + (track - thumb) * colOffset / (visibleCols.size() - view.columns());
                g.fill(ox + f, bottom + 1, right, bottom + BAR, ALT);
                HTHUMB.draw(g, 0, 0, x, bottom + 1, thumb, BAR - 1, 0);
            }
            // Submit the table surface before AE2 draws fluid sprites.
            g.flush();
            int qtyWidth = Math.min(38, f / 2);
            int qtyX = ox + f - qtyWidth - 6;
            text(g, t("matrix_material").getString(), ox + 5, oy + 8, qtyX - ox - 9, GraphColors.TEXT, .8F);
            text(g, t("matrix_need").getString(), qtyX, oy + 8, qtyWidth, GraphColors.MUTED_TEXT, .74F, true);
            if (model == null || graph == null) return;
            for (int c = colOffset; c < cmax; c++) {
                int id = visibleCols.getInt(c), x = ox + f + (c - colOffset) * column;
                if (id >= 0) {
                    Process step = (Process) graph.node(id);
                    icon(g, step.primaryOutput(), x + 5, oy + 5, 12);
                    text(g, step.primaryOutput().getDisplayName().getString(), x + 21, oy + 4, column - 27, GraphColors.TEXT, .8F);
                    text(g, "#" + step.stageIndex() + ":" + step.variantOrdinal() + " · ×" + step.executions().text(),
                            x + 21, oy + 13, column - 27, GraphColors.MUTED_TEXT, .72F);
                } else {
                    text(g, t("matrix_diagnostic").getString(), x + 6, oy + 8, column - 12, DIAG, .76F);
                }
            }
            for (int r = rowOffset; r < rmax; r++) {
                int y = headerBottom + (r - rowOffset) * ROW;
                if (y + 12 > bottom) break;
                Material row = visibleRows.get(r);
                icon(g, row.key(), ox + 5, y + 2, 10);
                boolean missing = row.missing().signum() > 0, unresolved = row.unresolved().signum() > 0;
                int color = missing || unresolved ? DIAG : GraphColors.TEXT;
                text(g, row.key().getDisplayName().getString(), ox + 19, y + 3, qtyX - ox - 23, color, .8F);
                var returned = returns.get(row.id());
                String quantity = missing ? t("matrix_short", row.missing().text()).getString() : unresolved ? "?" + row.unresolved().text() :
                        returned != null && returned.replacesDemand(row) ? returned.label().getString() : row.required().text();
                text(g, quantity, qtyX, y + 3, qtyWidth, color, .8F, true);
                for (int c = colOffset; c < cmax; c++) {
                    var edges = model.edges(row.id(), visibleCols.getInt(c));
                    if (!edges.isEmpty()) {
                        int x = ox + f + (c - colOffset) * column;
                        text(g, displayCell(edges), x + 6, y + 3, column - 12, cellColor(edges), .8F, true);
                    }
                }
            }
            if (visibleRows.isEmpty()) text(g, t("matrix_empty").getString(), ox + f + 6, headerBottom + 6, view.right() - f - 10, GraphColors.MUTED_TEXT, .8F);
        }
    }
}
