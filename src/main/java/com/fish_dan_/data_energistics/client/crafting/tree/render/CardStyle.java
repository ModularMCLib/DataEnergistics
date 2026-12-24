package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene.Card;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene.Slot;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/**
 * Read-only presentation of native Factory cards. The same pixel geometry is shared by the
 * live renderer, hit test and vector export. No coordinates of the native graph are changed.
 */
public final class CardStyle {

    private static final int VALUE_BAND = 20;
    private static final int RAIL_PLATE = 0xFFD9DAE3;
    private static final int ROW_SEAM = 0xFFC2C4D0;
    private static final int SLOT_RAIL = 0xFFB9BDCE;
    private static final int VALUE_STRIP = 0xFFCFD1DB;
    private static final int MACRO_FACE = 0xFFCBCCD4;
    private static final int MATERIAL_FACE = 0xFFDBDDE5;
    private static final int SHORTAGE_FACE = 0xFFEAD7DD;

    private CardStyle() {}

    public record IconBox(double x, double y, int side) {}

    public record GoalOutput(Slot port, Bounds well, IconBox icon, double textX, double textWidth) {}

    /** Draws the same rectangular decoration on the render thread or into one SVG export. */
    @FunctionalInterface
    public interface Paint<X extends Exception> {

        /** Paints a positive rectangle in graph coordinates, propagating any failure from the target. */
        void fill(double x, double y, double width, double height, int color) throws X;
    }

    public static boolean visible(@Nullable Bounds v, Card c) {
        return v == null || c.x() + c.w() >= v.x() && c.y() + c.h() >= v.y() && c.x() <= v.x() + v.width() && c.y() <= v.y() + v.height();
    }

    public static boolean headerIcon(Card c) {
        if (c.source() || !(c.node().viewNode().sourceNode() instanceof Process)) return true;
        // A hidden/clipped primary output must not leave the header without an actual item hit.
        return c.ports().stream().noneMatch(p -> p.primary() && p.produced());
    }

    public static @Nullable IconBox mainIcon(Card c, boolean macro) {
        if (c.source()) {
            int side = macro ? 24 : 16;
            return new IconBox(c.iconX(), c.y() + (c.h() - side) / 2, side);
        }
        if (macro) {
            int side = (int) Math.min(54, Math.max(24, c.h() * .43));
            return new IconBox(c.x() + c.w() / 2 - side / 2.0, c.y() + c.h() / 2 - side / 2.0 - 9, side);
        }
        return headerIcon(c) ? new IconBox(c.iconX(), c.iconY(), 16) : null;
    }

    static @Nullable GoalOutput goalOutput(PlacedNode node, ObjectList<Slot> ports, int rootId) {
        Slot goal = null;
        for (Slot port : ports) {
            if (port.input()) continue;
            if (goal != null || !port.primary() || port.source().materialId() != rootId) return null;
            goal = port;
        }
        if (goal == null) return null;
        double x = node.x() + 140, y = node.y() + GraphScene.HEADER + 4;
        double width = node.width() - 147, height = node.height() - GraphScene.HEADER - VALUE_BAND - 8;
        if (height < 28) return null;
        int side = Math.min(32, (int) height - 2);
        double center = y + height / 2;
        double textX = x + side + 15;
        return new GoalOutput(goal, new Bounds(x, y, width, height), new IconBox(x + 8, center - side / 2.0, side),
                textX, x + width - 7 - textX);
    }

    public static IconBox portIcon(Card card, Slot port) {
        var goal = card.goal();
        return goal != null && goal.port() == port ? goal.icon() : port.icon();
    }

    public static double titleX(Card c) {
        return c.x() + (headerIcon(c) ? 33 : 10);
    }

    public static double sideLabelX(Card c, boolean input) {
        return c.x() + (input ? (headerIcon(c) ? 33 : 10) : 142);
    }

    public static double titleY(Card c) {
        return c.y() + 8;
    }

    public static double titleWidth(Card c) {
        return c.x() + c.w() - 9 - titleX(c);
    }

    public static double valueY(Card c) {
        return c.y() + c.h() - 15;
    }

    public static String footerAmount(Card c) {
        return c.node().viewNode().sourceNode() instanceof Process ?
                Component.translatable("gui.data_energistics.plan_tree.card_runs", c.amount()).getString() : c.amount();
    }

    public static double footerAmountX(Card c) {
        return c.x() + 9;
    }

    public static double footerAmountWidth(Card c) {
        return c.w() * .47 - 12;
    }

    public static double footerMetaX(Card c) {
        return c.x() + c.w() * .47;
    }

    public static double footerMetaWidth(Card c) {
        return c.w() * .53 - 8;
    }

    public static String footerMeta(Card c) {
        return c.subtitle() + (c.cycle() >= 0 ? "   ↻ " + c.cycle() : "");
    }

    public record TextRow(double nameX, double nameY, double nameWidth, float nameScale,
                          double amountX, double amountY, double amountWidth, float amountScale) {}

    public static TextRow sourceText(Card card, boolean macro, int nameWidth, int amountWidth) {
        float nameScale = macro ? 1.25F : 1.03F;
        float amountScale = macro ? 1.3F : 1.12F;
        double left = card.x() + (macro ? 40 : 32);
        double center = card.y() + (card.h() - (macro ? 12 : 10)) / 2;
        return textRow(left, card.x() + card.w() - 7 - left, center, card.y() + 6, card.y() + 20,
                nameScale, amountScale, nameWidth, amountWidth);
    }

    public static TextRow portText(Card card, Slot port, boolean amounts) {
        int amountWidth = amounts ? port.quantityWidth() : 0;
        var goal = card.goal();
        if (goal != null && goal.port() == port) {
            double center = goal.well().y() + goal.well().height() / 2;
            return textRow(goal.textX(), goal.textWidth(), center - 6, center - 12, center + .5,
                    1.1F, 1.1F, port.labelWidth(), amountWidth);
        }
        return textRow(GraphScene.portTextX(card, port), GraphScene.portTextWidth(), port.y() - 5, port.y() - 11, port.y() + .5,
                1.03F, 1.03F, port.labelWidth(), amountWidth);
    }

    private static TextRow textRow(double x, double width, double sameY, double nameY, double amountY,
                                   float nameScale, float amountScale, int nameWidth, int amountWidth) {
        double amount = Math.min(width, amountWidth * (double) amountScale);
        double space = amountWidth > 0 ? width - amount - 6 : width;
        boolean wrap = amountWidth > 0 && nameWidth * (double) nameScale > space;
        float fittedAmountScale = amountWidth == 0 ? amountScale : (float) (amount / amountWidth);
        return new TextRow(x, wrap ? nameY : sameY, wrap ? width : space, nameScale,
                x + width - amount, wrap ? amountY : sameY, amount, fittedAmountScale);
    }

    public static String fitText(Font font, String value, int width, double max, float scale) {
        int budget = (int) Math.max(0, max / scale);
        if (width <= budget) return value;
        int ellipsis = font.width("…");
        return budget >= ellipsis ? font.plainSubstrByWidth(value, budget - ellipsis) + "…" : "";
    }

    public static int amountColor(Card c) {
        return c.missing() ? GraphColors.MISSING : GraphColors.ACCENT;
    }

    public static int portAmountColor(Slot p) {
        return p.diagnosticOnly() ? GraphColors.DIAGNOSTIC : p.returned() ? GraphColors.RETURN_PORT : p.produced() ? GraphColors.OUTPUT : GraphColors.ACCENT;
    }

    public static String sideLabel(Card c, boolean input) {
        if (!input && c.goal() != null) return Component.translatable("gui.data_energistics.plan_tree.final_output").getString();
        if (!(c.node().viewNode().sourceNode() instanceof Process))
            return Component.translatable("gui.data_energistics.plan_tree.card_" + (input ? "pool_in" : "pool_out")).getString();
        return Component.translatable("gui.data_energistics.plan_tree.role." + (input ? "input" : "output")).getString();
    }

    public static boolean hasSide(Card c, boolean input) {
        return c.ports().stream().anyMatch(p -> p.input() == input);
    }

    public static boolean diagnosticOnly(Card c) {
        return !c.ports().isEmpty() && c.ports().stream().allMatch(Slot::diagnosticOnly);
    }

    public static boolean showBridge(Card c) {
        // A neutral material pool or a diagnostic evidence card is not a recipe/machine.
        return c.node().viewNode().sourceNode() instanceof Process &&
                c.ports().stream().anyMatch(p -> p.input() && p.consumed()) &&
                c.ports().stream().anyMatch(p -> !p.input() && (p.produced() || p.returned()));
    }

    public static double bridgeY(Card c) {
        return c.y() + GraphScene.HEADER + (c.h() - GraphScene.HEADER - VALUE_BAND) / 2;
    }

    public static <X extends Exception> void chrome(Card c, boolean macro, boolean selected, boolean related, Paint<X> g) throws X {
        double x = c.x(), y = c.y(), w = c.w(), h = c.h();
        int edge = c.missing() ? GraphColors.MISSING : c.cycle() >= 0 ? GraphColors.LOOP_BORDER : PlanSkin.OUTLINE;
        int face = c.missing() ? SHORTAGE_FACE : c.source() ? MATERIAL_FACE : macro ? MACRO_FACE : RAIL_PLATE;
        plate(g, x, y, w, h, face, edge);
        if (selected) {
            ring(g, x + 1, y + 1, w - 2, h - 2, GraphColors.ACCENT);
            rect(g, x + 2, y + 2, w - 4, 1, PlanSkin.SELECTED_RIM);
            rect(g, x + 2, y + 3, 1, h - 6, PlanSkin.SELECTED_RIM);
        } else if (related) {
            ring(g, x + 1, y + 1, w - 2, h - 2, 0xFF6995AB);
        }
        if (c.source()) {
            // A compact tag: the icon is the single physical recessed item slot, not a second card.
            if (!macro) rect(g, x + 28, y + 5, 1, h - 10, ROW_SEAM);
            return;
        }
        if (macro) return;
        int title = c.cycle() >= 0 ? GraphColors.LOOP_HEADER : PlanSkin.PANEL;
        double header = GraphScene.HEADER;
        rect(g, x + 3, y + 3, w - 6, header - 4, title);
        rect(g, x + 3, y + header - 1, w - 6, 1, PlanSkin.LOW);
        rect(g, x + 4, y + header, w - 8, 1, PlanSkin.RIM);
        // Use the native engine's previously empty value band; no change in port/line coordinates.
        rect(g, x + 3, y + h - VALUE_BAND, w - 6, VALUE_BAND - 3, VALUE_STRIP);
        rect(g, x + 3, y + h - VALUE_BAND, w - 6, 1, PlanSkin.LOW);
        rect(g, x + 4, y + h - VALUE_BAND + 1, w - 8, 1, PlanSkin.RIM);
        rect(g, x + w * .47 - 4, y + h - VALUE_BAND + 4, 1, VALUE_BAND - 9, ROW_SEAM);
        if (hasSide(c, true) && hasSide(c, false)) {
            double top = y + header + 7, bottom = y + h - VALUE_BAND - 7;
            if (showBridge(c)) {
                double cy = bridgeY(c);
                rect(g, x + w / 2 - .5, top, 1, cy - 7 - top, ROW_SEAM);
                rect(g, x + w / 2 - .5, cy + 7, 1, bottom - cy - 7, ROW_SEAM);
            } else rect(g, x + w / 2 - .5, top, 1, bottom - top, ROW_SEAM);
        }
        var goal = c.goal();
        if (goal != null) {
            var well = goal.well();
            inset(g, well.x(), well.y(), well.width(), well.height(), PlanSkin.PANEL);
        }
        for (boolean input : new boolean[] { true, false }) {
            var ports = c.ports().stream().filter(p -> p.input() == input).sorted(Comparator.comparingDouble(Slot::y)).toList();
            // Group only the real icon lane, not the whole label column. The lip remains continuous
            // across adjacent ports; an actual native inter-cluster gap stays open.
            for (int i = 0; i < ports.size() && (input || goal == null);) {
                int j = i;
                while (j + 1 < ports.size() && ports.get(j + 1).y() - ports.get(j).y() <= GraphScene.ROW + .1) j++;
                double px = ports.get(i).icon().x() - 3, py = ports.get(i).y() - 11, ph = ports.get(j).y() + 11 - py;
                inset(g, px, py, 22, ph, SLOT_RAIL);
                i = j + 1;
            }
            for (int i = 0; i < ports.size(); i++) {
                var p = ports.get(i);
                if (i + 1 < ports.size() && ports.get(i + 1).y() - p.y() <= GraphScene.ROW + .1) {
                    double start = input ? c.x() + 30 : c.x() + 142;
                    rect(g, start, p.y() + 13, 82, 1, ROW_SEAM);
                }
                if (p.connected()) {
                    // Pin color matches native origin; it remains on the inside of the real anchor.
                    double px = input ? x + 3 : x + w - 5;
                    rect(g, px, p.y() - 4, 2, 8, p.color());
                }
            }
        }
    }

    private static <X extends Exception> void rect(Paint<X> g, double x, double y, double w, double h, int color) throws X {
        if (w > 0 && h > 0) g.fill(x, y, w, h, color);
    }

    private static <X extends Exception> void ring(Paint<X> g, double x, double y, double w, double h, int color) throws X {
        rect(g, x, y, w, 1, color);
        rect(g, x, y + 1, 1, h - 2, color);
        rect(g, x + w - 1, y + 1, 1, h - 2, color);
        rect(g, x, y + h - 1, w, 1, color);
    }

    private static <X extends Exception> void inset(Paint<X> g, double x, double y, double w, double h, int face) throws X {
        rect(g, x, y, w, h, face);
        rect(g, x, y, w, 1, PlanSkin.SHADOW);
        rect(g, x, y + 1, 1, h - 2, PlanSkin.SHADOW);
        rect(g, x, y + h - 1, w, 1, PlanSkin.RIM);
        rect(g, x + w - 1, y + 1, 1, h - 2, PlanSkin.RIM);
    }

    private static <X extends Exception> void plate(Paint<X> g, double x, double y, double w, double h, int face, int border) throws X {
        rect(g, x, y, w, h, border);
        rect(g, x + 1, y + 1, w - 2, h - 2, face);
        rect(g, x + 1, y + 1, w - 2, 1, PlanSkin.RIM);
        rect(g, x + 1, y + 2, 1, h - 5, PlanSkin.RIM);
        rect(g, x + 1, y + h - 3, w - 2, 2, PlanSkin.LOW);
        rect(g, x + w - 2, y + 2, 1, h - 5, PlanSkin.LOW);
    }
}
