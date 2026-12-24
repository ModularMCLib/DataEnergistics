package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene.*;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Point;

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
public final class GraphRenderer {

    private static final SpriteTexture SLOT = PlanSkin.entry();
    private final GraphScene scene;
    private final ObjectArrayList<Card> visible = new ObjectArrayList<>();

    public GraphRenderer(GraphScene scene) {
        this.scene = scene;
    }

    public void draw(GuiGraphics graphics, boolean amounts, int selected, IntSet highlight, IntSet active,
                     @Nullable Bounds viewport, float pixelScale, float zoom) {
        visible.clear();
        for (Card card : scene.cards()) if (CardStyle.visible(viewport, card)) visible.add(card);
        boolean macro = GraphScene.macro(zoom, visible.size());
        boolean detail = GraphScene.detail(zoom, visible.size()) || (!macro && pixelScale * 26 >= 20 && visible.size() <= 120);
        GraphStrokes strokes = new GraphStrokes(graphics, pixelScale, viewport);
        // Draw each output port as a single net.
        for (var net : scene.nets()) {
            for (var w : net.wires()) drawWire(strokes, w, w.width(active.contains(w.route().routeId()), macro) + 2, GraphColors.CANVAS, viewport);
            for (var w : net.wires()) {
                double width = w.width(active.contains(w.route().routeId()), macro);
                drawWire(strokes, w, width, w.color(), viewport);
                if (!macro && !w.diagnostic() && w.points().size() > 1) {
                    Point p = w.points().getLast(), q = w.points().get(w.points().size() - 2);
                    if (w.route().multiSourceTarget() && w.route().multiSourceCount() >= 3) {
                        // Leave room for separate input pins.
                        strokes.line(p.x() - Math.signum(p.x() - q.x()) * 4.2, p.y(), p.x(), p.y(), width + 1, w.color());
                    } else strokes.arrow(q.x(), q.y(), p.x(), p.y(), w.terminal(), Math.max(1, width * .8), w.color());
                    if (w.returned()) {
                        var start = w.points().getFirst();
                        double r = 3;
                        strokes.line(start.x() - r, start.y(), start.x(), start.y() - r, 1.25, GraphColors.RETURN_PORT);
                        strokes.line(start.x(), start.y() - r, start.x() + r, start.y(), 1.25, GraphColors.RETURN_PORT);
                        strokes.line(start.x() + r, start.y(), start.x(), start.y() + r, 1.25, GraphColors.RETURN_PORT);
                        strokes.line(start.x(), start.y() + r, start.x() - r, start.y(), 1.25, GraphColors.RETURN_PORT);
                    }
                }
            }
            // Draw the junction once for the entire net.
            for (var t : net.tees()) if (visible(viewport, t.point().x() - 2, t.point().y() - 2, 4, 4)) {
                double x = t.point().x(), y = t.point().y();
                strokes.fill(x - 1.05, y - 1.05, x + 1.05, y + 1.05, 0xFF000000 | t.color());
            }
        }
        if (!macro && amounts) for (var label : scene.labels()) if (label.trunk() || detail || active.contains(label.routeId())) {
            double x = label.point().x(), y = label.point().y();
            if (!visible(viewport, x - 23, y - 5, 46, 10)) continue;
            double w = Math.min(46, Math.max(12, Minecraft.getInstance().font.width(label.amount()) * .80 + 6));
            bevel(strokes, x - w / 2, y - 5, w, 10, PlanSkin.LIGHT, PlanSkin.LOW, false);
        }
        strokes.flush();
        for (Card c : visible) {
            CardStyle.chrome(c, macro, c.id() == selected, highlight.contains(c.id()), (x, y, w, h, color) -> strokes.fill(x, y, x + w, y + h, color));
            if (!macro && !c.source() && CardStyle.showBridge(c)) {
                double cx = c.x() + c.w() / 2, cy = CardStyle.bridgeY(c);
                // Neutral bridge only when this actual recipe has visible productive I/O.
                strokes.line(cx - 7, cy, cx + 7, cy, 1.3, GraphColors.MUTED_TEXT);
                strokes.arrow(cx - 7, cy, cx + 7, cy, 5, 1.3, GraphColors.MUTED_TEXT);
            }
        }
        strokes.flush();
        for (Card c : visible) {
            var main = CardStyle.mainIcon(c, macro);
            if (main != null && (c.source() || !macro)) slot(graphics, main.x(), main.y(), main.side());
            if (!macro && !c.source()) for (var port : c.ports()) slot(graphics, port.iconX(), port.iconY(), 16);
        }
        graphics.flush();
        if (!macro && amounts) for (var label : scene.labels()) if (label.trunk() || detail || active.contains(label.routeId())) {
            double x = label.point().x(), y = label.point().y();
            if (visible(viewport, x - 23, y - 5, 46, 10)) centered(graphics, label.amount(), x, y - 4, 40, .8F, label.color());
        }
        for (Card c : visible) {
            graphics.flush();
            var main = CardStyle.mainIcon(c, macro);
            if (main != null) icon(graphics, c.key(), main.x(), main.y(), main.side());
            if (c.source()) {
                var font = Minecraft.getInstance().font;
                int nameWidth = font.width(c.label());
                int amountWidth = amounts ? font.width(c.amount()) : 0;
                var row = CardStyle.sourceText(c, macro, nameWidth, amountWidth);
                text(graphics, c.label(), row.nameX(), row.nameY(), row.nameWidth(), row.nameScale(), GraphColors.TEXT, nameWidth);
                if (amountWidth > 0) {
                    float scale = (float) Math.min(row.amountScale(), row.amountWidth() / amountWidth);
                    drawText(graphics, c.amount(), row.amountX(), row.amountY(), scale, CardStyle.amountColor(c));
                }
            } else if (macro) {
                double cx = c.x() + c.w() / 2, cy = c.y() + c.h() / 2, s = main.side();
                centered(graphics, c.label(), cx, cy + s / 2 - 3, c.w() - 10, 1.7F, GraphColors.TEXT);
                if (amounts) centered(graphics, c.amount(), cx, cy + s / 2 + 12, c.w() - 10, 1.35F, CardStyle.amountColor(c));
            } else {
                text(graphics, c.label(), CardStyle.titleX(c), CardStyle.titleY(c), CardStyle.titleWidth(c), 1.20F, GraphColors.TEXT);

                if (CardStyle.diagnosticOnly(c)) {
                    text(graphics, Component.translatable("gui.data_energistics.plan_tree.kind.diagnostic").getString(), CardStyle.sideLabelX(c, true), c.y() + 25, c.w() - 44, .9F, GraphColors.DIAGNOSTIC);
                } else {
                    if (CardStyle.hasSide(c, true)) text(graphics, CardStyle.sideLabel(c, true), CardStyle.sideLabelX(c, true), c.y() + 25, 105, .9F, GraphColors.TEXT);
                    if (CardStyle.hasSide(c, false)) text(graphics, CardStyle.sideLabel(c, false), CardStyle.sideLabelX(c, false), c.y() + 25, 104, .9F, GraphColors.TEXT);
                }
                if (amounts) quantity(graphics, CardStyle.footerAmount(c), CardStyle.footerAmountX(c), CardStyle.valueY(c), CardStyle.footerAmountWidth(c), 1.08F, CardStyle.amountColor(c));
                text(graphics, CardStyle.footerMeta(c), amounts ? CardStyle.footerMetaX(c) : c.x() + 9, CardStyle.valueY(c) + 1, amounts ? CardStyle.footerMetaWidth(c) : c.w() - 18, .90F, c.cycle() >= 0 ? GraphColors.LOOP : GraphColors.MUTED_TEXT);
                for (var port : c.ports()) {
                    icon(graphics, port.key(), port.iconX(), port.iconY(), 16);
                    double tx = GraphScene.portTextX(c, port), tw = GraphScene.portTextWidth();
                    if (detail) text(graphics, CardStyle.portName(port), tx, port.y() - 10, tw, .98F, GraphColors.TEXT);
                    if (amounts) quantity(graphics, port.quantity(), tx, detail ? port.y() + 2 : port.y() - 5, tw, 1.10F, CardStyle.portAmountColor(port));
                }
            }
        }
    }

    private static void drawWire(GraphStrokes strokes, Wire wire, double width, int color, @Nullable Bounds viewport) {
        var points = wire.points();
        boolean dashed = wire.dashed();
        double dash = wire.diagnostic() ? 3 : 8, period = dash * 1.75;
        double distance = 0;
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1), b = points.get(i);
            double dx = b.x() - a.x(), dy = b.y() - a.y();
            double length = Math.abs(dx) + Math.abs(dy);
            if (length == 0) continue;
            if (visible(viewport, Math.min(a.x(), b.x()) - width, Math.min(a.y(), b.y()) - width, Math.abs(dx) + 2 * width, Math.abs(dy) + 2 * width)) {
                double stepX = dx / length, stepY = dy / length;
                Point next = i + 1 < points.size() ? points.get(i + 1) : b;
                boolean turn = dx == 0 ? b.x() != next.x() : b.y() != next.y();
                // Each strip has a flat end. Extend the incoming strip over the outside corner at a turn.
                double join = turn ? width / 2 : 0;
                if (!dashed) {
                    strokes.line(a.x(), a.y(), b.x() + stepX * join, b.y() + stepY * join, width, color);
                } else {
                    for (double done = 0; done < length;) {
                        double phase = (distance + done) % period;
                        double part = Math.min(length - done, phase < dash ? dash - phase : period - phase);
                        if (part < 1e-6) part = Math.min(length - done, 1e-4);
                        if (phase < dash) {
                            double end = done + part;
                            if (end >= length && (distance + length) % period < dash) end += join;
                            strokes.line(a.x() + stepX * done, a.y() + stepY * done, a.x() + stepX * end, a.y() + stepY * end, width, color);
                        }
                        done += part;
                    }
                }
            }
            distance += length;
        }
    }

    private static void slot(GuiGraphics g, double x, double y, int side) {
        SLOT.draw(g, 0, 0, (float) (x - 1), (float) (y - 1), side + 2, side + 2, 0);
    }

    private static void bevel(GraphStrokes s, double x, double y, double w, double h, int fill, int border, boolean inset) {
        if (w < 2 || h < 2) return;
        s.fill(x, y, x + w, y + h, border);
        s.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        if (w < 4 || h < 4) return;
        int upper = inset ? PlanSkin.SHADOW : PlanSkin.RIM, lower = inset ? PlanSkin.RIM : PlanSkin.LOW;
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
        text(g, t, x, y, max, scale, color, Minecraft.getInstance().font.width(t));
    }

    private static void text(GuiGraphics g, String t, double x, double y, double max, float scale, int color, int width) {
        var f = Minecraft.getInstance().font;
        int budget = (int) Math.max(0, max / scale);
        String value = width <= budget ? t : budget >= f.width("…") ? f.plainSubstrByWidth(t, budget - f.width("…")) + "…" : "";
        drawText(g, value, x, y, scale, color);
    }

    private static void drawText(GuiGraphics g, String value, double x, double y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(Minecraft.getInstance().font, value, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void quantity(GuiGraphics g, String t, double x, double y, double max, float scale, int color) {
        int width = Minecraft.getInstance().font.width(t);
        float fitted = width == 0 ? scale : (float) Math.min(scale, Math.max(.78, max / width));
        text(g, t, x, y, max, fitted, color, width);
    }

    private static void centered(GuiGraphics g, String t, double x, double y, double max, float scale, int c) {
        int width = Minecraft.getInstance().font.width(t);
        text(g, t, x - Math.min(max, width * scale) / 2, y, max, scale, c, width);
    }

    private static boolean visible(@Nullable Bounds v, double x, double y, double w, double h) {
        return v == null || x + w >= v.x() && y + h >= v.y() && x <= v.x() + v.width() && y <= v.y() + v.height();
    }
}
