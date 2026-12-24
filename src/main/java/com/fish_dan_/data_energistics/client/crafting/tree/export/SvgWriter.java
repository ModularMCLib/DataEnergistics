package com.fish_dan_.data_energistics.client.crafting.tree.export;

import com.fish_dan_.data_energistics.client.crafting.tree.render.CardStyle;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CardStyle.IconBox;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphColors;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene.Label;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphScene.Slot;
import com.fish_dan_.data_energistics.client.crafting.tree.render.PlanSkin;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.Bounds;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;

import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.PngInfo;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Writer;
import java.util.Base64;
import java.util.function.ToIntFunction;

/** Snapshots client font measurements once; all geometry and XML streaming thereafter run on the IO worker. */
final class SvgWriter {

    private static final int MAX_PLATE_PNG_BYTES = 1024 * 1024;
    private final PlanLayout layout;
    private final GraphScene scene;
    private final Object2IntMap<AEKey> iconIds = new Object2IntOpenHashMap<>();
    private final Object2IntMap<String> textWidths = new Object2IntOpenHashMap<>();
    private final Reference2ObjectMap<Slot, String> clippedLabels = new Reference2ObjectOpenHashMap<>();
    private final boolean showAmounts;
    private final @Nullable Resource labelPlate;
    private final ObjectList<AEKey> keys = new ObjectArrayList<>();

    public SvgWriter(CraftingPlanGraph graph, PlanLayout layout, boolean showAmounts) throws IOException {
        Bounds bounds = layout.bounds();
        if (!Double.isFinite(bounds.x()) || !Double.isFinite(bounds.y()) || !Double.isFinite(bounds.width()) || !Double.isFinite(bounds.height()) || bounds.width() <= 0 || bounds.height() <= 0) {
            throw new IllegalArgumentException("The crafting graph must have finite, positive export bounds");
        }
        this.layout = layout;
        this.showAmounts = showAmounts;
        this.scene = GraphScene.build(graph, layout);
        var client = Minecraft.getInstance();
        this.labelPlate = showAmounts && !scene.labels().isEmpty() ?
                client.getResourceManager().getResourceOrThrow(PlanSkin.LABEL_PLATE.texture()) : null;
        var font = client.font;
        ToIntFunction<String> measure = font::width;
        ToIntFunction<AEKey> registerIcon = key -> {
            this.keys.add(key);
            return this.keys.size() - 1;
        };
        for (var c : this.scene.cards()) {
            this.iconIds.computeIfAbsent(c.key(), registerIcon);
            textWidths.computeIfAbsent(c.amount(), measure);
            if (c.source()) textWidths.computeIfAbsent(c.label(), measure);
            else textWidths.computeIfAbsent(CardStyle.footerAmount(c), measure);
            for (var port : c.ports()) {
                this.iconIds.computeIfAbsent(port.key(), registerIcon);
                if (c.source()) continue;
                if (showAmounts) textWidths.putIfAbsent(port.quantity(), port.quantityWidth());
                var row = CardStyle.portText(c, port, showAmounts);
                String label = CardStyle.fitText(font, port.label(), port.labelWidth(), row.nameWidth(), row.nameScale());
                if (label.equals(port.label())) textWidths.putIfAbsent(label, port.labelWidth());
                else {
                    this.clippedLabels.put(port, label);
                    textWidths.computeIfAbsent(label, measure);
                }
            }
        }
        if (showAmounts) for (var label : this.scene.labels()) textWidths.putIfAbsent(label.amount(), label.textWidth());
    }

    public ObjectList<AEKey> keys() {
        return this.keys;
    }

    public void begin(Writer output) throws IOException {
        Bounds bounds = this.layout.bounds();
        output.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        output.write("<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\"" + bounds.width() + "\" height=\"" + bounds.height() + "\" viewBox=\"" + bounds.x() + " " + bounds.y() + " " + bounds.width() + " " + bounds.height() + "\">\n");
        output.write("<desc>Crafting plan: vector nodes, connections and text; embedded native AEKey raster icons.</desc>\n<defs>\n");
        if (this.labelPlate != null) defineLabelPlate(output, this.labelPlate);
    }

    public void finish(Writer out) throws IOException {
        CardStyle.Paint<IOException> paint = (x, y, w, h, color) -> rect(out, x, y, w, h, color);
        out.write("</defs>\n");
        out.write("<g data-layout=\"calculator-cirrus-factory-port-layout\">\n");
        for (var net : scene.nets()) {
            for (var w : net.wires()) {
                if (w.points().size() < 2) continue;
                StringBuilder path = new StringBuilder();
                for (int i = 0; i < w.points().size(); i++) {
                    var p = w.points().get(i);
                    path.append(i == 0 ? "M " : " L ").append(p.x()).append(' ').append(p.y());
                }
                String dash = w.dashed() ? " stroke-dasharray=\"" + (w.diagnostic() ? "3 2.25" : "8 6") + "\"" : "";
                double width = w.width(false, false);
                out.write("<path d=\"" + path + "\" fill=\"none\" stroke=\"" + color(GraphColors.CANVAS) + "\" stroke-width=\"" + (width + 2) + "\"" + dash + "/>\n");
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
                        out.write("<path d=\"M " + (a.x() - 3) + " " + a.y() + " l 3 -3 3 3 -3 3 z\" fill=\"none\" stroke=\"" + color(GraphColors.RETURN_PORT) + "\" stroke-width=\"1.25\"><title>Returned material port</title></path>\n");
                    }
                }
            }
            for (var t : net.tees()) out.write("<rect data-cirrus-tee=\"" + escape(t.fromPortId()) + "\" x=\"" + (t.point().x() - 1.05) + "\" y=\"" + (t.point().y() - 1.05) + "\" width=\"2.1\" height=\"2.1\" fill=\"" + color(t.color()) + "\"><title>CalculatorCirrus shared material branch</title></rect>\n");
        }
        if (showAmounts) for (var label : scene.labels()) {
            writeLabelPlate(out, label);
            label.paintAccent(paint);
            fittedText(out, label.amount(), label.x() + 4, label.y() + 1, label.width() - 7, label.scale(), GraphColors.TEXT);
        }
        for (var c : scene.cards()) {
            out.write("<g data-cirrus-card=\"" + c.id() + "\"><title>" + escape(c.label()) + "</title>\n");
            CardStyle.chrome(c, false, false, false, paint);
            if (!c.source() && CardStyle.showBridge(c)) {
                double cy = CardStyle.bridgeY(c);
                out.write("<path d=\"M " + (c.x() + c.w() / 2 - 7) + " " + cy + " h 14 m -5 -3 l 5 3 -5 3\" stroke=\"" + color(GraphColors.MUTED_TEXT) + "\" stroke-width=\"1.3\" fill=\"none\"/>\n");
            }
            var main = CardStyle.mainIcon(c, false);
            if (main != null) icon(out, c.key(), main);
            if (c.source()) {
                var row = CardStyle.sourceText(c, false, textWidths.getInt(c.label()), showAmounts ? textWidths.getInt(c.amount()) : 0);
                text(out, c.label(), row.nameX(), row.nameY(), row.nameWidth(), row.nameScale(), GraphColors.TEXT);
                if (showAmounts) fittedText(out, c.amount(), row.amountX(), row.amountY(), row.amountWidth(), row.amountScale(), CardStyle.amountColor(c));
            } else {
                text(out, c.label(), CardStyle.titleX(c), CardStyle.titleY(c), CardStyle.titleWidth(c), 1.2, GraphColors.TEXT);

                if (CardStyle.diagnosticOnly(c)) {
                    text(out, Component.translatable("gui.data_energistics.plan_tree.kind.diagnostic").getString(), CardStyle.sideLabelX(c, true), c.y() + 25, c.w() - 44, .9, GraphColors.DIAGNOSTIC);
                } else {
                    if (CardStyle.hasSide(c, true)) text(out, CardStyle.sideLabel(c, true), CardStyle.sideLabelX(c, true), c.y() + 25, 105, .9, GraphColors.TEXT);
                    if (CardStyle.hasSide(c, false)) text(out, CardStyle.sideLabel(c, false), CardStyle.sideLabelX(c, false), c.y() + 25, 104, .9, GraphColors.TEXT);
                }
                if (showAmounts) fittedText(out, CardStyle.footerAmount(c), CardStyle.footerAmountX(c), CardStyle.valueY(c), CardStyle.footerAmountWidth(c), 1.08, CardStyle.amountColor(c));
                text(out, CardStyle.footerMeta(c), showAmounts ? CardStyle.footerMetaX(c) : c.x() + 9, CardStyle.valueY(c) + 1, showAmounts ? CardStyle.footerMetaWidth(c) : c.w() - 18, .90, c.cycle() >= 0 ? GraphColors.LOOP : GraphColors.MUTED_TEXT);
            }
            for (var p : c.ports()) {
                out.write("<g data-cirrus-port=\"" + p.processId() + ":" + p.source().materialId() + ":" + p.input() + ":" + p.source().row() + "\" data-cirrus-original=\"" + escape(p.source().originalEdgeIds().toString()) + "\"><title>" + escape(p.label() + " " + p.quantity()) + "</title>\n");
                if (!c.source()) {
                    icon(out, p.key(), CardStyle.portIcon(c, p));
                    var row = CardStyle.portText(c, p, showAmounts);
                    fittedText(out, clippedLabels.getOrDefault(p, p.label()), row.nameX(), row.nameY(), row.nameWidth(), row.nameScale(), GraphColors.TEXT);
                    if (showAmounts)
                        fittedText(out, p.quantity(), row.amountX(), row.amountY(), row.amountWidth(), row.amountScale(), CardStyle.portAmountColor(p));
                }
                out.write("</g>\n");
            }
            out.write("</g>\n");
        }
        out.write("</g>\n</svg>\n");
    }

    private static void defineLabelPlate(Writer out, Resource resource) throws IOException {
        byte[] png;
        try (var stream = resource.open()) {
            png = stream.readNBytes(MAX_PLATE_PNG_BYTES + 1);
        }
        if (png.length > MAX_PLATE_PNG_BYTES) throw new IOException("Crafting graph label texture exceeds the 1 MiB SVG texture budget");
        var image = PngInfo.fromBytes(png);
        var plate = PlanSkin.LABEL_PLATE;
        if (image.width() < plate.width() || image.height() < plate.height()) throw new IOException("Crafting graph label texture is smaller than the doll card sprite");
        out.write("<image id=\"label-plate-image\" width=\"" + image.width() + "\" height=\"" + image.height() +
                "\" image-rendering=\"pixelated\" xlink:href=\"data:image/png;base64," + Base64.getEncoder().encodeToString(png) + "\"/>\n");
        int[] x = { 0, plate.rim(), plate.width() - plate.rim(), plate.width() };
        int[] y = { 0, plate.rim(), plate.height() - plate.bottom(), plate.height() };
        for (int row = 0; row < 3; row++) for (int column = 0; column < 3; column++) {
            out.write("<symbol id=\"label-plate-" + (3 * row + column) + "\" viewBox=\"" + x[column] + " " + y[row] + " " +
                    (x[column + 1] - x[column]) + " " + (y[row + 1] - y[row]) +
                    "\" preserveAspectRatio=\"none\" overflow=\"hidden\"><use xlink:href=\"#label-plate-image\"/></symbol>\n");
        }
    }

    private static void writeLabelPlate(Writer out, Label label) throws IOException {
        var plate = PlanSkin.LABEL_PLATE;
        double rim = plate.rim() * plate.scale(), bottom = plate.bottom() * plate.scale();
        double width = label.width();
        double y = label.y();
        for (int row = 0; row < 3; row++) {
            double height = row == 0 ? rim : row == 1 ? Label.HEIGHT - rim - bottom : bottom;
            double x = label.x();
            for (int column = 0; column < 3; column++) {
                double part = column == 1 ? width - 2 * rim : rim;
                out.write("<use xlink:href=\"#label-plate-" + (3 * row + column) + "\" x=\"" + x + "\" y=\"" + y +
                        "\" width=\"" + part + "\" height=\"" + height + "\"/>\n");
                x += part;
            }
            y += height;
        }
    }

    private void icon(Writer out, AEKey key, IconBox box) throws IOException {
        double x = box.x(), y = box.y();
        int side = box.side();
        rect(out, x - 1, y - 1, side + 2, side + 2, PlanSkin.PANEL);
        rect(out, x, y, side, side, PlanSkin.RAISED);
        rect(out, x, y, side, 1, PlanSkin.RAIL);
        String position = side == 16 ? "x=\"" + x + "\" y=\"" + y + "\"" :
                "transform=\"translate(" + x + " " + y + ") scale(" + (side / 16.0) + ")\"";
        out.write("<use xlink:href=\"#icon-" + this.iconIds.getInt(key) + "\" " + position + "/>\n");
    }

    private void fittedText(Writer out, String value, double x, double y, double width, double scale, int argb) throws IOException {
        // Use the measured Minecraft width so the SVG font fits the same row.
        double length = Math.min(width, textWidths.getInt(value) * scale);
        if (length <= 0) return;
        out.write("<svg x=\"" + x + "\" y=\"" + y + "\" width=\"" + width + "\" height=\"" + (11 * scale) + "\" overflow=\"hidden\"><title>" + escape(value) + "</title><text x=\"0\" y=\"" + (7 * scale) + "\" font-family=\"sans-serif\" font-size=\"" + (8 * scale) + "\" textLength=\"" + length + "\" lengthAdjust=\"spacingAndGlyphs\" fill=\"" + color(argb) + "\">" + escape(value) + "</text></svg>\n");
    }

    private static void text(Writer out, String value, double x, double y, double width, double scale, int argb) throws IOException {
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
