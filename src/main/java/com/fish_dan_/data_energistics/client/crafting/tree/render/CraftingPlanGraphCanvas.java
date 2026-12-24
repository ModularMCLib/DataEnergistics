package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.Layout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.ReferencePort;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.GraphView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import appeng.api.stacks.AEKey;

import net.minecraft.client.renderer.Rect2i;
import net.minecraft.util.Mth;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** A read-only LDLib2 pan/zoom canvas. A single drawn surface avoids thousands of live widget/layout nodes. */
public final class CraftingPlanGraphCanvas extends GraphView {

    public enum Framing {
        OVERVIEW,
        FIT
    }

    private static final float MIN_SCALE = 0.1F;
    private static final float OVERVIEW_SCALE = 0.8F;
    private final Surface surface = new Surface();
    private @Nullable CraftingPlanGraph graph;
    private @Nullable CraftingPlanGraphRenderer renderer;
    private @Nullable Layout graphLayout;
    private int selectedNode = -1;
    private final Int2ObjectMap<IntArrayList> incidentRoutes = new Int2ObjectOpenHashMap<>();
    private final IntOpenHashSet highlighted = new IntOpenHashSet();
    private final IntOpenHashSet highlightedRoutes = new IntOpenHashSet();
    private int highlightedNode = -1;

    public CraftingPlanGraphCanvas() {
        graphViewStyle(style -> style.allowPan(true).allowZoom(true).minScale(MIN_SCALE).maxScale(10F).lodEnabled(true)
                .lodSimplifiedPixelScale(1.5F).lodBlockPixelScale(0.23F)
                .gridLineColor(CraftingPlanGraphPalette.GRID).gridAccentColor(CraftingPlanGraphPalette.GRID_ACCENT).gridLineWidth(0.5F));
        style(style -> style.backgroundTexture(CraftingPlanSkin.inset(CraftingPlanGraphPalette.CANVAS)));
        this.surface.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(0).top(0));
        addContentChild(this.surface);
    }

    public UIElement surface() {
        return this.surface;
    }

    public void clearGraph() {
        this.graph = null;
        this.renderer = null;
        this.graphLayout = null;
        this.incidentRoutes.clear();
        this.selectedNode = -1;
        this.highlightedNode = -1;
        this.highlighted.clear();
        this.highlightedRoutes.clear();
    }

    public void show(CraftingPlanGraph graph, Layout layout) {
        if (this.graph != graph || this.graphLayout != layout) {
            this.graph = graph;
            this.graphLayout = layout;
            this.renderer = new CraftingPlanGraphRenderer(graph, layout);
            indexRoutes(layout);
            rebuildHighlight(this.highlightedNode >= 0 ? this.highlightedNode : this.selectedNode);
        }
        this.surface.layout(style -> style.width((float) layout.bounds().width()).height((float) layout.bounds().height()));
    }

    public void setViewport(float offsetX, float offsetY, float scale) {
        setOffsetX(offsetX);
        setOffsetY(offsetY);
        setScale(scale);
        refreshContentTransform();
    }

    /** Center the existing layout after the viewport settles. Explicit fit uses all available space. */
    public void frame(Framing framing) {
        if (this.graphLayout == null) return;
        Bounds b = this.graphLayout.bounds();
        fit((float) b.x() - 12, (float) b.y() - 12, (float) (b.x() + b.width()) + 12,
                (float) (b.y() + b.height()) + 12, 0.1F);
        float scale = Math.min(1F, getScale());
        if (framing == Framing.OVERVIEW) scale = Math.max(MIN_SCALE, scale * OVERVIEW_SCALE);
        setViewport((float) (b.x() + (b.width() - getContentWidth() / scale) / 2),
                (float) (b.y() + (b.height() - getContentHeight() / scale) / 2), scale);
    }

    public @Nullable PlacedNode nodeAt(double mouseX, double mouseY) {
        if (this.graphLayout == null || !isMouseOverContent((float) mouseX, (float) mouseY)) return null;
        Vector2f point = this.surface.getLocalMouse((float) mouseX, (float) mouseY);
        double x = point.x - this.surface.getPositionX();
        double y = point.y - this.surface.getPositionY();
        for (PlacedNode node : this.graphLayout.nodes()) if (node.contains(x, y)) return node;
        return null;
    }

    public record IconHit(AEKey key, Rect2i bounds, @Nullable ReferencePort port) {}

    private Rect2i rectAt(double x, double y, int side) {
        Vector2f pos = this.surface.localToWorld(new Vector2f(this.surface.getPositionX() + (float) x, this.surface.getPositionY() + (float) y));
        Vector2f size = this.surface.localToWorldNormal(new Vector2f(side, side));
        return new Rect2i((int) Math.floor(pos.x), (int) Math.floor(pos.y), Math.max(1, (int) Math.ceil(size.x)), Math.max(1, (int) Math.ceil(size.y)));
    }

    public @Nullable IconHit iconAt(PlacedNode node, double mouseX, double mouseY) {
        if (this.renderer == null) return null;
        var referencePlan = this.renderer.plan();
        var card = referencePlan.cardById().get(node.id());
        if (card == null) return null;
        // Match the actual renderer's viewport-dependent macro decision and icon rectangles.
        var viewport = new Bounds(getOffsetX(), getOffsetY(), getContentWidth() / getScale(), getContentHeight() / getScale());
        int visibleCount = 0;
        for (var c : referencePlan.cards()) if (CirrusCardVisuals.visible(viewport, c) && ++visibleCount > 250) break;
        boolean macro = CirrusPlanPresentation.macro(getScale(), visibleCount);
        var main = CirrusCardVisuals.mainIcon(card, macro);
        if (main != null) {
            var b = rectAt(main.x(), main.y(), main.side());
            if (b.contains((int) mouseX, (int) mouseY)) return new IconHit(card.key(), b, null);
        }
        if (!macro && !card.source()) for (var p : card.ports()) {
            var b = rectAt(p.iconX(), p.iconY(), 16);
            if (b.contains((int) mouseX, (int) mouseY)) return new IconHit(p.key(), b, p.source());
        }
        return null;
    }

    public Vector2f screenPosition(PlacedNode node) {
        return this.surface.localToWorld(new Vector2f(this.surface.getPositionX() + (float) node.x(),
                this.surface.getPositionY() + (float) node.y()));
    }

    public void center(PlacedNode node) {
        setViewport((float) (node.x() + node.width() / 2 - getContentWidth() / getScale() / 2),
                (float) (node.y() + node.height() / 2 - getContentHeight() / getScale() / 2), getScale());
    }

    /** Jump from the structure table without making the player zoom in again. */
    public void readAt(PlacedNode node) {
        setScale(Math.max(1F, getScale()));
        center(node);
    }

    /** For a tiny shortage explanation show both the deficit and its target, but never shrink dense graphs. */
    public boolean showSmallShortageContext() {
        if (this.graphLayout == null || this.graphLayout.nodes().size() > 3) return false;
        Bounds b = this.graphLayout.bounds();
        double w = getContentWidth(), h = getContentHeight();
        if (w <= 16 || h <= 16 || b.width() <= 0 || b.height() <= 0) return false;
        var scale = (float) Math.min(1.2, Math.min((w - 16) / b.width(), (h - 16) / b.height()));
        if (scale < 0.82F) return false;
        setViewport((float) (b.x() + b.width() / 2 - w / (2 * scale)),
                (float) (b.y() + b.height() / 2 - h / (2 * scale)), scale);
        return true;
    }

    public void select(int nodeId) {
        this.selectedNode = nodeId;
        rebuildHighlight(this.highlightedNode >= 0 ? this.highlightedNode : nodeId);
    }

    public void highlight(@Nullable PlacedNode node) {
        if ((node == null ? -1 : node.id()) == this.highlightedNode) return;
        this.highlightedNode = node == null ? -1 : node.id();
        rebuildHighlight(this.highlightedNode >= 0 ? this.highlightedNode : this.selectedNode);
    }

    @Override
    protected void onMouseDown(UIEvent event) {
        if (isMouseOverContent(event.x, event.y) && (event.button == 2 || event.button == 0 && nodeAt(event.x, event.y) == null)) {
            startDrag(new DragOffset(getOffsetX(), getOffsetY()), null);
        }
    }

    @Override
    protected void onMouseWheel(UIEvent event) {
        if (!isMouseOverContent(event.x, event.y)) return;
        float oldScale = getScale();
        float scale = Mth.clamp(oldScale + event.deltaY * 0.1F, MIN_SCALE, 10F);
        var local = getLocalMouse(event.x, event.y);
        float x = local.x - getPositionX();
        float y = local.y - getPositionY();
        setViewport(getOffsetX() + x / oldScale - x / scale, getOffsetY() + y / oldScale - y / scale, scale);
        event.stopPropagation();
    }

    /** Only the viewport is an exclusion area; offscreen graph bounds must not consume EMI sidebar space. */
    @Override
    public void appendExtraAreas(List<Rect2i> areas) {
        areas.add(new Rect2i((int) getPositionX(), (int) getPositionY(), (int) getSizeWidth(), (int) getSizeHeight()));
    }

    private final class Surface extends UIElement {

        @Override
        public void drawBackgroundAdditional(GUIContext context) {
            if (renderer == null || graphLayout == null) return;
            context.graphics.pose().pushPose();
            context.graphics.pose().translate(getPositionX(), getPositionY(), 0);
            renderer.draw(context.graphics, true, selectedNode, highlighted,
                    highlightedRoutes,
                    new Bounds(getOffsetX(), getOffsetY(), CraftingPlanGraphCanvas.this.getContentWidth() / getScale(), CraftingPlanGraphCanvas.this.getContentHeight() / getScale()),
                    getPixelScale(), getScale());
            context.graphics.pose().popPose();
        }

        @Override
        public void appendExtraAreas(List<Rect2i> areas) {
            // This logical surface can be much larger than the screen; its parent owns the exclusion viewport.
        }
    }

    private void indexRoutes(Layout layout) {
        this.incidentRoutes.clear();
        for (int routeId = 0; routeId < layout.edges().size(); routeId++) {
            var route = layout.edges().get(routeId);
            this.incidentRoutes.computeIfAbsent(route.source(), unused -> new IntArrayList()).add(routeId);
            if (route.target() != route.source()) {
                this.incidentRoutes.computeIfAbsent(route.target(), unused -> new IntArrayList()).add(routeId);
            }
        }
    }

    private void rebuildHighlight(int nodeId) {
        this.highlighted.clear();
        this.highlightedRoutes.clear();
        if (nodeId < 0 || this.graph == null || this.graphLayout == null) return;
        this.highlighted.add(nodeId);
        var incident = this.incidentRoutes.get(nodeId);
        if (incident != null) this.highlightedRoutes.addAll(incident);
        for (var port : this.graphLayout.referencePorts()) if (port.materialId() == nodeId || port.processId() == nodeId) {
            this.highlighted.add(port.processId());
            this.highlightedRoutes.addAll(port.routeIds());
        }
        for (var cycle : this.graphLayout.referenceCycles()) if (cycle.nodeIds().contains(nodeId)) {
            this.highlighted.addAll(cycle.nodeIds());
            this.highlightedRoutes.addAll(cycle.routeIds());
        }
    }
}
