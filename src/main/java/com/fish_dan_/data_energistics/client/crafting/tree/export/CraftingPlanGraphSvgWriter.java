package com.fish_dan_.data_energistics.client.crafting.tree.export;

import com.fish_dan_.data_energistics.client.crafting.tree.render.CirrusCardVisuals;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CirrusPlanPresentation;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CraftingPlanGraphPalette;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CraftingPlanSkin;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.Layout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;

import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.io.IOException;
import java.io.Writer;
import java.util.function.ToIntFunction;

/** Snapshots client font measurements once; all geometry and XML streaming thereafter run on the IO worker. */
final class CraftingPlanGraphSvgWriter {

    private final Layout layout;
    private final CirrusPlanPresentation.Plan cirrusPlan;
    private final Object2IntMap<AEKey> cirrusIcons = new Object2IntOpenHashMap<>();
    private final Object2IntMap<String> referenceQuantityWidths = new Object2IntOpenHashMap<>();
    private final boolean referenceAmounts;
    private final ObjectList<AEKey> keys = new ObjectArrayList<>();

    CraftingPlanGraphSvgWriter(CraftingPlanGraph graph, Layout layout, boolean showAmounts) {
        Bounds bounds = layout.bounds();
        if (!Double.isFinite(bounds.x()) || !Double.isFinite(bounds.y()) || !Double.isFinite(bounds.width()) || !Double.isFinite(bounds.height()) || bounds.width() <= 0 || bounds.height() <= 0) {
            throw new IllegalArgumentException("The crafting graph must have finite, positive export bounds");
        }
        this.layout = layout;
        this.referenceAmounts = showAmounts;
        this.cirrusPlan = CirrusPlanPresentation.build(graph, layout);
        ToIntFunction<String> measure = Minecraft.getInstance().font::width;
        ToIntFunction<AEKey> registerIcon = key -> {
            this.keys.add(key);
            return this.keys.size() - 1;
        };
        for (var c : this.cirrusPlan.cards()) {
            this.cirrusIcons.computeIfAbsent(c.key(), registerIcon);
            referenceQuantityWidths.computeIfAbsent(c.amount(), measure);
            referenceQuantityWidths.computeIfAbsent(CirrusCardVisuals.footerAmount(c), measure);
            for (var port : c.ports()) {
                this.cirrusIcons.computeIfAbsent(port.key(), registerIcon);
                referenceQuantityWidths.computeIfAbsent(port.quantity(), measure);
            }
        }
    }

    ObjectList<AEKey> keys() {
        return this.keys;
    }

    void begin(Writer output) throws IOException {
        Bounds bounds = this.layout.bounds();
        output.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        output.write("<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\"" + bounds.width() + "\" height=\"" + bounds.height() + "\" viewBox=\"" + bounds.x() + " " + bounds.y() + " " + bounds.width() + " " + bounds.height() + "\">\n");
        output.write("<desc>Crafting plan: vector nodes, connections and text; embedded native AEKey raster icons.</desc>\n<defs>\n");
    }

    void finish(Writer out) throws IOException {
        out.write("</defs>\n");
        var plan = this.cirrusPlan;
        out.write("<g data-layout=\"calculator-cirrus-factory-port-layout\">\n");
        for (var net : plan.nets()) {
            for (var w : net.wires()) {
                if (w.points().size() < 2) continue;
                StringBuilder path = new StringBuilder();
                for (int i = 0; i < w.points().size(); i++) {
                    var p = w.points().get(i);
                    path.append(i == 0 ? "M " : " L ").append(p.x()).append(' ').append(p.y());
                }
                String dash = w.dashed() ? " stroke-dasharray=\"" + (w.diagnostic() ? "3 2.25" : "8 6") + "\"" : "";
                double width = w.width(false, false);
                out.write("<path d=\"" + path + "\" fill=\"none\" stroke=\"" + color(CraftingPlanGraphPalette.CANVAS) + "\" stroke-width=\"" + (width + 2) + "\"" + dash + "/>\n");
                out.write("<path data-cirrus-route=\"" + w.route().routeId() + "\" data-cirrus-net=\"" + escape(w.route().fromPortId()) + "\" d=\"" + path + "\" fill=\"none\" stroke=\"" + color(w.color()) + "\" stroke-width=\"" + width + "\" stroke-linejoin=\"miter\"" + dash + "/>\n");
                if (!w.diagnostic()) {
                    var p = w.points().getLast();
                    var q = w.points().get(w.points().size() - 2);
                    double len = Math.hypot(p.x() - q.x(), p.y() - q.y());
                    if (len > 0) {
                        double dx = (p.x() - q.x()) / len, dy = (p.y() - q.y()) / len;
                        if (w.route().multiSourceTarget() && w.route().multiSourceCount() >= 3) {
                            out.write("<path d=\"M " + (p.x() - 4.2 * dx) + " " + (p.y() - 4.2 * dy) + " L " + p.x() + " " + p.y() + "\" fill=\"none\" stroke=\"" + color(w.color()) + "\" stroke-width=\"" + (width + 1) + "\"/>\n");
                        } else {
                            double d = Math.min(w.terminal(), len), x = p.x() - dx * d, y = p.y() - dy * d;
                            out.write("<path d=\"M " + (x + dy * d * .55) + " " + (y - dx * d * .55) + " L " + p.x() + " " + p.y() + " L " + (x - dy * d * .55) + " " + (y + dx * d * .55) + "\" fill=\"none\" stroke=\"" + color(w.color()) + "\" stroke-width=\"" + Math.max(1, width * .8) + "\"/>\n");
                        }
                    }
                    if (w.returned()) {
                        var a = w.points().getFirst();
                        out.write("<path d=\"M " + (a.x() - 3) + " " + a.y() + " l 3 -3 3 3 -3 3 z\" fill=\"none\" stroke=\"" + color(CraftingPlanGraphPalette.RETURN_PORT) + "\" stroke-width=\"1.25\"><title>Returned material port</title></path>\n");
                    }
                }
            }
            for (var t : net.tees()) out.write("<rect data-cirrus-tee=\"" + escape(t.fromPortId()) + "\" x=\"" + (t.point().x() - 1.05) + "\" y=\"" + (t.point().y() - 1.05) + "\" width=\"2.1\" height=\"2.1\" fill=\"" + color(t.color()) + "\"><title>CalculatorCirrus shared material branch</title></rect>\n");
        }
        if (referenceAmounts) for (var label : plan.labels()) {
            double x = label.point().x(), y = label.point().y(), w = Math.min(46, Math.max(12, label.amount().codePointCount(0, label.amount().length()) * 4.1 + 6));
            skinBevel(out, x - w / 2, y - 5, w, 10, CraftingPlanSkin.LIGHT, CraftingPlanSkin.LOW, false);
            cirrusText(out, label.amount(), x - w / 2 + 3, y - 4, w - 6, .8, label.color());
        }
        for (var c : plan.cards()) {
            out.write("<g data-cirrus-card=\"" + c.id() + "\"><title>" + escape(c.label()) + "</title>\n");
            CirrusCardVisuals.chrome(c, false, false, false, (x, y, w, h, col) -> rect(out, x, y, w, h, col));
            if (!c.source() && CirrusCardVisuals.showBridge(c)) {
                double cy = CirrusCardVisuals.bridgeY(c);
                out.write("<path d=\"M " + (c.x() + c.w() / 2 - 7) + " " + cy + " h 14 m -5 -3 l 5 3 -5 3\" stroke=\"" + color(CraftingPlanGraphPalette.MUTED_TEXT) + "\" stroke-width=\"1.3\" fill=\"none\"/>\n");
            }
            var main = CirrusCardVisuals.mainIcon(c, false);
            if (main != null) cirrusIcon(out, c.key(), main.x(), main.y());
            if (c.source()) {
                double tx = CirrusCardVisuals.sourceTextX(c, false), tw = CirrusCardVisuals.sourceTextWidth(c, false);
                cirrusText(out, c.label(), tx, c.y() + 6, tw, 1.03, CraftingPlanGraphPalette.TEXT);
                if (referenceAmounts) cirrusQuantity(out, c.amount(), tx, c.y() + 20, tw, 1.12, CirrusCardVisuals.amountColor(c));
            } else {
                cirrusText(out, c.label(), CirrusCardVisuals.titleX(c), CirrusCardVisuals.titleY(c), CirrusCardVisuals.titleWidth(c), 1.2, CraftingPlanGraphPalette.TEXT);

                if (CirrusCardVisuals.diagnosticOnly(c)) {
                    cirrusText(out, Component.translatable("gui.data_energistics.plan_tree.kind.diagnostic").getString(), CirrusCardVisuals.sideLabelX(c, true), c.y() + 25, c.w() - 44, .9, CraftingPlanGraphPalette.DIAGNOSTIC);
                } else {
                    if (CirrusCardVisuals.hasSide(c, true)) cirrusText(out, CirrusCardVisuals.sideLabel(c, true), CirrusCardVisuals.sideLabelX(c, true), c.y() + 25, 105, .9, CraftingPlanGraphPalette.TEXT);
                    if (CirrusCardVisuals.hasSide(c, false)) cirrusText(out, CirrusCardVisuals.sideLabel(c, false), CirrusCardVisuals.sideLabelX(c, false), c.y() + 25, 104, .9, CraftingPlanGraphPalette.TEXT);
                }
                if (referenceAmounts) cirrusQuantity(out, CirrusCardVisuals.footerAmount(c), CirrusCardVisuals.footerAmountX(c), CirrusCardVisuals.valueY(c), CirrusCardVisuals.footerAmountWidth(c), 1.08, CirrusCardVisuals.amountColor(c));
                cirrusText(out, CirrusCardVisuals.footerMeta(c), referenceAmounts ? CirrusCardVisuals.footerMetaX(c) : c.x() + 9, CirrusCardVisuals.valueY(c) + 1, referenceAmounts ? CirrusCardVisuals.footerMetaWidth(c) : c.w() - 18, .90, c.cycle() >= 0 ? CraftingPlanGraphPalette.LOOP : CraftingPlanGraphPalette.MUTED_TEXT);
            }
            for (var p : c.ports()) {
                out.write("<g data-cirrus-port=\"" + p.processId() + ":" + p.source().materialId() + ":" + p.input() + ":" + p.source().row() + "\" data-cirrus-original=\"" + escape(p.source().originalEdgeIds().toString()) + "\"><title>" + escape(p.label() + " " + p.quantity()) + "</title>\n");
                if (!c.source()) {
                    cirrusIcon(out, p.key(), p.iconX(), p.iconY());
                    double px = CirrusPlanPresentation.portTextX(c, p), tw = CirrusPlanPresentation.portTextWidth();
                    cirrusText(out, CirrusCardVisuals.portName(p), px, p.y() - 10, tw, .98, CraftingPlanGraphPalette.TEXT);
                    if (referenceAmounts) cirrusQuantity(out, p.quantity(), px, p.y() + 2, tw, 1.1, CirrusCardVisuals.portAmountColor(p));
                }
                out.write("</g>\n");
            }
            out.write("</g>\n");
        }
        out.write("</g>\n</svg>\n");
    }

    private void cirrusIcon(Writer out, AEKey key, double x, double y) throws IOException {
        rect(out, x - 1, y - 1, 18, 18, CraftingPlanSkin.PANEL);
        rect(out, x, y, 16, 16, CraftingPlanSkin.RAISED);
        rect(out, x, y, 16, 1, CraftingPlanSkin.RAIL);
        out.write("<use xlink:href=\"#icon-" + this.cirrusIcons.getInt(key) + "\" x=\"" + x + "\" y=\"" + y + "\"/>\n");
    }

    /** SVG preserves the vector edges and exact colors of the native DE panel lip. */
    private static void skinBevel(Writer out, double x, double y, double w, double h, int fill, int border, boolean inset) throws IOException {
        rect(out, x, y, w, h, border);
        rect(out, x + 1, y + 1, w - 2, h - 2, fill);
        if (w < 4 || h < 4) return;
        int upper = inset ? CraftingPlanSkin.SHADOW : CraftingPlanSkin.RIM, lower = inset ? CraftingPlanSkin.RIM : CraftingPlanSkin.LOW;
        rect(out, x + 1, y + 1, w - 2, 1, upper);
        rect(out, x + 1, y + 2, 1, h - 4, upper);
        rect(out, x + 1, y + h - 2, w - 2, 1, lower);
        rect(out, x + w - 2, y + 2, 1, h - 4, lower);
    }

    private void cirrusQuantity(Writer out, String value, double x, double y, double width, double scale, int argb) throws IOException {
        // SVG text is a different font; retain all signs/digits/units and fit the measured original
        // string rather than silently cropping its suffix in the view box.
        double length = Math.min(width, referenceQuantityWidths.getInt(value) * scale);
        if (length <= 0) return;
        out.write("<svg x=\"" + x + "\" y=\"" + y + "\" width=\"" + width + "\" height=\"" + (11 * scale) + "\" overflow=\"hidden\"><title>" + escape(value) + "</title><text x=\"0\" y=\"" + (7 * scale) + "\" font-family=\"sans-serif\" font-size=\"" + (8 * scale) + "\" textLength=\"" + length + "\" lengthAdjust=\"spacingAndGlyphs\" fill=\"" + color(argb) + "\">" + escape(value) + "</text></svg>\n");
    }

    private static void cirrusText(Writer out, String value, double x, double y, double width, double scale, int argb) throws IOException {
        // Full exact display string is retained in the title; at most the same rectangle as the native row is visible.
        out.write("<svg x=\"" + x + "\" y=\"" + y + "\" width=\"" + width + "\" height=\"" + (11 * scale) + "\" overflow=\"hidden\"><title>" + escape(value) + "</title><text x=\"0\" y=\"" + (7 * scale) + "\" font-family=\"sans-serif\" font-size=\"" + (8 * scale) + "\" fill=\"" + color(argb) + "\">" + escape(value) + "</text></svg>\n");
    }

    private static void rect(Writer output, double x, double y, double width, double height, int color) throws IOException {
        output.write("<rect x=\"" + x + "\" y=\"" + y + "\" width=\"" + width + "\" height=\"" + height + "\" fill=\"" + color(color) + "\"/>\n");
    }

    private static String color(int argb) {
        return "#" + Integer.toHexString((argb & 0xFFFFFF) | 0x1000000).substring(1);
    }

    /** XML 1.0 escapes both markup and invalid controls without splitting supplementary Unicode characters. */
    private static String escape(String value) {
        StringBuilder result = new StringBuilder(value.length());
        value.codePoints().forEach(codePoint -> {
            switch (codePoint) {
                case '&' -> result.append("&amp;");
                case '<' -> result.append("&lt;");
                case '>' -> result.append("&gt;");
                case '"' -> result.append("&quot;");
                case '\'' -> result.append("&apos;");
                default -> {
                    if (codePoint == 9 || codePoint == 10 || codePoint == 13 || codePoint >= 0x20 && codePoint <= 0xD7FF || codePoint >= 0xE000 && codePoint <= 0xFFFD || codePoint >= 0x10000 && codePoint <= 0x10FFFF) {
                        result.appendCodePoint(codePoint);
                    } else {
                        result.append('\uFFFD');
                    }
                }
            }
        });
        return result.toString();
    }
}
