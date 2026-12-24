package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.client.crafting.tree.render.CirrusPlanPresentation.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.Layout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Point;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

/**
 * LDLib2-native drawing of the imported FactoryPortLayout geometry. AE item/fluid icons and amounts remain DE-specific.
 */
public final class CraftingPlanGraphRenderer {

    private static final SpriteTexture SLOT = CraftingPlanSkin.entry();
    private final Plan plan;
    private final ObjectArrayList<Card> visible = new ObjectArrayList<>();

    public CraftingPlanGraphRenderer(CraftingPlanGraph graph, Layout layout) {
        this.plan = CirrusPlanPresentation.build(graph, layout);
    }

    Plan plan() {
        return this.plan;
    }

    public static AEKey key(PlacedNode node) {
        return node.viewNode().sourceNode() instanceof Material material ? material.key() : ((Process) node.viewNode().sourceNode()).primaryOutput();
    }

    public void draw(GuiGraphics graphics, boolean amounts, int selected, IntSet highlight, IntSet active,
                     @Nullable Bounds viewport, float pixelScale, float zoom) {
        visible.clear();
        for (Card card : plan.cards()) if (CirrusCardVisuals.visible(viewport, card)) visible.add(card);
        boolean macro = CirrusPlanPresentation.macro(zoom, visible.size());
        boolean detail = CirrusPlanPresentation.detail(zoom, visible.size()) || (!macro && pixelScale * 26 >= 20 && visible.size() <= 120);
        CraftingPlanGraphStrokes strokes = new CraftingPlanGraphStrokes(graphics, pixelScale, viewport);
        // The reference groups wires by exact originating port, not by item name or route color.
        for (var net : plan.nets()) {
            for (var w : net.wires()) drawWire(strokes, w, w.width(active.contains(w.route().routeId()), macro) + 2, CraftingPlanGraphPalette.CANVAS, viewport);
            for (var w : net.wires()) {
                double width = w.width(active.contains(w.route().routeId()), macro);
                drawWire(strokes, w, width, w.color(), viewport);
                if (!macro && !w.diagnostic() && w.points().size() > 1) {
                    Point p = w.points().getLast(), q = w.points().get(w.points().size() - 2);
                    if (w.route().multiSourceTarget() && w.route().multiSourceCount() >= 3) {
                        // Native M7 gold-finger terminal, no duplicate arrows at a congested input.
                        strokes.line(p.x() - Math.signum(p.x() - q.x()) * 4.2, p.y(), p.x(), p.y(), width + 1, w.color());
                    } else strokes.arrow(q.x(), q.y(), p.x(), p.y(), w.terminal(), Math.max(1, width * .8), w.color());
                    if (w.returned()) {
                        var start = w.points().getFirst();
                        double r = 3;
                        strokes.line(start.x() - r, start.y(), start.x(), start.y() - r, 1.25, CraftingPlanGraphPalette.RETURN_PORT);
                        strokes.line(start.x(), start.y() - r, start.x() + r, start.y(), 1.25, CraftingPlanGraphPalette.RETURN_PORT);
                        strokes.line(start.x() + r, start.y(), start.x(), start.y() + r, 1.25, CraftingPlanGraphPalette.RETURN_PORT);
                        strokes.line(start.x(), start.y() + r, start.x() - r, start.y(), 1.25, CraftingPlanGraphPalette.RETURN_PORT);
                    }
                }
            }
            // Exactly the native tee location. The thick copper meeting is not an invented intermediate dot.
            for (var t : net.tees()) if (visible(viewport, t.point().x() - 2, t.point().y() - 2, 4, 4)) {
                double x = t.point().x(), y = t.point().y();
                strokes.fill(x - 1.05, y - 1.05, x + 1.05, y + 1.05, 0xFF000000 | t.color());
            }
        }
        if (!macro && amounts) for (var label : plan.labels()) if (label.trunk() || detail || active.contains(label.routeId())) {
            double x = label.point().x(), y = label.point().y();
            if (!visible(viewport, x - 23, y - 5, 46, 10)) continue;
            double w = Math.min(46, Math.max(12, Minecraft.getInstance().font.width(label.amount()) * .80 + 6));
            bevel(strokes, x - w / 2, y - 5, w, 10, CraftingPlanSkin.LIGHT, CraftingPlanSkin.LOW, false);
        }
        strokes.flush();
        for (Card c : visible) {
            CirrusCardVisuals.chrome(c, macro, c.id() == selected, highlight.contains(c.id()), (x, y, w, h, color) -> strokes.fill(x, y, x + w, y + h, color));
            if (!macro && !c.source() && CirrusCardVisuals.showBridge(c)) {
                double cx = c.x() + c.w() / 2, cy = CirrusCardVisuals.bridgeY(c);
                // Neutral bridge only when this actual recipe has visible productive I/O.
                strokes.line(cx - 7, cy, cx + 7, cy, 1.3, CraftingPlanGraphPalette.MUTED_TEXT);
                strokes.arrow(cx - 7, cy, cx + 7, cy, 5, 1.3, CraftingPlanGraphPalette.MUTED_TEXT);
            }
        }
        strokes.flush();
        for (Card c : visible) {
            var main = CirrusCardVisuals.mainIcon(c, macro);
            if (main != null && (c.source() || !macro)) slot(graphics, main.x(), main.y(), main.side());
            if (!macro && !c.source()) for (var port : c.ports()) slot(graphics, port.iconX(), port.iconY(), 16);
        }
        graphics.flush();
        if (!macro && amounts) for (var label : plan.labels()) if (label.trunk() || detail || active.contains(label.routeId())) {
            double x = label.point().x(), y = label.point().y();
            if (visible(viewport, x - 23, y - 5, 46, 10)) centered(graphics, label.amount(), x, y - 4, 40, .8F, label.color());
        }
        for (Card c : visible) {
            graphics.flush();
            var main = CirrusCardVisuals.mainIcon(c, macro);
            if (main != null) icon(graphics, c.key(), main.x(), main.y(), main.side());
            if (c.source()) {
                double tx = CirrusCardVisuals.sourceTextX(c, macro), tw = CirrusCardVisuals.sourceTextWidth(c, macro);
                text(graphics, c.label(), tx, c.y() + 6, tw, macro ? 1.25F : 1.03F, CraftingPlanGraphPalette.TEXT);
                if (amounts) quantity(graphics, c.amount(), tx, c.y() + 20, tw, macro ? 1.3F : 1.12F, CirrusCardVisuals.amountColor(c));
            } else if (macro) {
                double cx = c.x() + c.w() / 2, cy = c.y() + c.h() / 2, s = main.side();
                centered(graphics, c.label(), cx, cy + s / 2 - 3, c.w() - 10, 1.7F, CraftingPlanGraphPalette.TEXT);
                if (amounts) centered(graphics, c.amount(), cx, cy + s / 2 + 12, c.w() - 10, 1.35F, CirrusCardVisuals.amountColor(c));
            } else {
                text(graphics, c.label(), CirrusCardVisuals.titleX(c), CirrusCardVisuals.titleY(c), CirrusCardVisuals.titleWidth(c), 1.20F, CraftingPlanGraphPalette.TEXT);

                if (CirrusCardVisuals.diagnosticOnly(c)) {
                    text(graphics, Component.translatable("gui.data_energistics.plan_tree.kind.diagnostic").getString(), CirrusCardVisuals.sideLabelX(c, true), c.y() + 25, c.w() - 44, .9F, CraftingPlanGraphPalette.DIAGNOSTIC);
                } else {
                    if (CirrusCardVisuals.hasSide(c, true)) text(graphics, CirrusCardVisuals.sideLabel(c, true), CirrusCardVisuals.sideLabelX(c, true), c.y() + 25, 105, .9F, CraftingPlanGraphPalette.TEXT);
                    if (CirrusCardVisuals.hasSide(c, false)) text(graphics, CirrusCardVisuals.sideLabel(c, false), CirrusCardVisuals.sideLabelX(c, false), c.y() + 25, 104, .9F, CraftingPlanGraphPalette.TEXT);
                }
                if (amounts) quantity(graphics, CirrusCardVisuals.footerAmount(c), CirrusCardVisuals.footerAmountX(c), CirrusCardVisuals.valueY(c), CirrusCardVisuals.footerAmountWidth(c), 1.08F, CirrusCardVisuals.amountColor(c));
                text(graphics, CirrusCardVisuals.footerMeta(c), amounts ? CirrusCardVisuals.footerMetaX(c) : c.x() + 9, CirrusCardVisuals.valueY(c) + 1, amounts ? CirrusCardVisuals.footerMetaWidth(c) : c.w() - 18, .90F, c.cycle() >= 0 ? CraftingPlanGraphPalette.LOOP : CraftingPlanGraphPalette.MUTED_TEXT);
                for (var port : c.ports()) {
                    icon(graphics, port.key(), port.iconX(), port.iconY(), 16);
                    double tx = CirrusPlanPresentation.portTextX(c, port), tw = CirrusPlanPresentation.portTextWidth();
                    if (detail) text(graphics, CirrusCardVisuals.portName(port), tx, port.y() - 10, tw, .98F, CraftingPlanGraphPalette.TEXT);
                    if (amounts) quantity(graphics, port.quantity(), tx, detail ? port.y() + 2 : port.y() - 5, tw, 1.10F, CirrusCardVisuals.portAmountColor(port));
                }
            }
        }
    }

    private static void drawWire(CraftingPlanGraphStrokes s, Wire w, double width, int color, @Nullable Bounds viewport) {
        double distance = 0;
        for (int i = 1; i < w.points().size(); i++) {
            Point a = w.points().get(i - 1), b = w.points().get(i);
            double len = Math.hypot(b.x() - a.x(), b.y() - a.y());
            if (len <= 0) continue;
            if (visible(viewport, Math.min(a.x(), b.x()) - width, Math.min(a.y(), b.y()) - width, Math.abs(a.x() - b.x()) + 2 * width, Math.abs(a.y() - b.y()) + 2 * width)) {
                if (!w.dashed()) s.line(a.x(), a.y(), b.x(), b.y(), width, color);
                else {
                    double dash = w.diagnostic() ? 3 : 8, period = dash * 1.75;
                    for (double done = 0; done < len;) {
                        double phase = (distance + done) % period, part = Math.min(len - done, phase < dash ? dash - phase : period - phase);
                        if (part < 1e-6) part = Math.min(len - done, 1e-4);
                        if (phase < dash) s.line(a.x() + (b.x() - a.x()) * done / len, a.y() + (b.y() - a.y()) * done / len, a.x() + (b.x() - a.x()) * (done + part) / len, a.y() + (b.y() - a.y()) * (done + part) / len, width, color);
                        done += part;
                    }
                }
            }
            distance += len;
        }
    }

    private static void slot(GuiGraphics g, double x, double y, int side) {
        SLOT.draw(g, 0, 0, (float) (x - 1), (float) (y - 1), side + 2, side + 2, 0);
    }

    private static void bevel(CraftingPlanGraphStrokes s, double x, double y, double w, double h, int fill, int border, boolean inset) {
        if (w < 2 || h < 2) return;
        s.fill(x, y, x + w, y + h, border);
        s.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        if (w < 4 || h < 4) return;
        int upper = inset ? CraftingPlanSkin.SHADOW : CraftingPlanSkin.RIM, lower = inset ? CraftingPlanSkin.RIM : CraftingPlanSkin.LOW;
        s.fill(x + 1, y + 1, x + w - 1, y + 2, upper);
        s.fill(x + 1, y + 2, x + 2, y + h - 2, upper);
        s.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, lower);
        s.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, lower);
    }

    private static void icon(GuiGraphics g, AEKey key, double x, double y, double size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale((float) size / 16, (float) size / 16, 1);
        AEKeyRendering.drawInGui(Minecraft.getInstance(), g, 0, 0, key);
        g.pose().popPose();
    }

    private static void text(GuiGraphics g, String t, double x, double y, double max, float scale, int color) {
        var f = Minecraft.getInstance().font;
        int budget = (int) Math.max(0, max / scale);
        String value = f.width(t) <= budget ? t : budget >= f.width("…") ? f.plainSubstrByWidth(t, budget - f.width("…")) + "…" : "";
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(f, value, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void quantity(GuiGraphics g, String t, double x, double y, double max, float scale, int color) {
        int width = Minecraft.getInstance().font.width(t);
        float fitted = width == 0 ? scale : (float) Math.min(scale, Math.max(.78, max / width));
        text(g, t, x, y, max, fitted, color);
    }

    private static void centered(GuiGraphics g, String t, double x, double y, double max, float scale, int c) {
        text(g, t, x - Math.min(max, Minecraft.getInstance().font.width(t) * scale) / 2, y, max, scale, c);
    }

    private static boolean visible(@Nullable Bounds v, double x, double y, double w, double h) {
        return v == null || x + w >= v.x() && y + h >= v.y() && x <= v.x() + v.width() && y <= v.y() + v.height();
    }
}
