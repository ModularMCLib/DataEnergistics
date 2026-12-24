/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Port-level geometry and neutral {@link PresentationGroup} clustering metadata (v2.4 §2).
 *
 * <p>
 * Content types are encoded strictly via neutral cluster boxes, {@link PortShape}, and text labels
 * — never via {@link PresentationGroup#accentColor()}.
 */
public final class FactoryPortAnchor {

    private static final Namespace itemTypeId = Namespace.ofMc("item");
    private static final Namespace fluidTypeId = Namespace.ofMc("fluid");

    private FactoryPortAnchor() {}

    /** Content-type port geometry (v2.4 §2.1 & §5.5). Color always represents source, never type. */
    public enum PortShape {
        square,
        circle,
        hex,
        triangle,
        diamond
    }

    /** Exact anchor for one input/output port inside a machine card or {@link SourceCardModel}. */
    public record PortAnchor(
                             String portId,
                             String nodeId,
                             StackKey resource,
                             boolean input,
                             boolean catalyst,
                             boolean byproduct,
                             boolean primaryOutput,
                             float chance,
                             double ratePerSecond,
                             long catalystPerMachine,
                             Namespace groupId,
                             int groupSortOrder,
                             PortShape shape,
                             float relX,
                             float relY,
                             boolean connected,
                             boolean multiSource,
                             boolean inlineSink,
                             boolean targetSink,
                             @Nullable ByproductPolicy byproductPolicy,
                             FactoryPlanSnapshot.@Nullable SourceKind inlineSourceKind,
                             List<String> sourceOriginKeys) {

        public PortAnchor {
            Objects.requireNonNull(portId, "portId");
            Objects.requireNonNull(nodeId, "nodeId");
            Objects.requireNonNull(resource, "resource");
            Objects.requireNonNull(groupId, "groupId");
            Objects.requireNonNull(shape, "shape");
            sourceOriginKeys = sourceOriginKeys == null ? List.of() : List.copyOf(sourceOriginKeys);
        }

        public PortAnchor withRelY(float newRelY) {
            return new PortAnchor(
                    portId,
                    nodeId,
                    resource,
                    input,
                    catalyst,
                    byproduct,
                    primaryOutput,
                    chance,
                    ratePerSecond,
                    catalystPerMachine,
                    groupId,
                    groupSortOrder,
                    shape,
                    relX,
                    newRelY,
                    connected,
                    multiSource,
                    inlineSink,
                    targetSink,
                    byproductPolicy,
                    inlineSourceKind,
                    sourceOriginKeys);
        }

        public PortAnchor withConnectionState(boolean isConnected, boolean isMultiSource, List<String> origins) {
            return new PortAnchor(
                    portId,
                    nodeId,
                    resource,
                    input,
                    catalyst,
                    byproduct,
                    primaryOutput,
                    chance,
                    ratePerSecond,
                    catalystPerMachine,
                    groupId,
                    groupSortOrder,
                    shape,
                    relX,
                    relY,
                    isConnected,
                    isMultiSource,
                    inlineSink,
                    targetSink,
                    byproductPolicy,
                    inlineSourceKind,
                    origins);
        }
    }

    /** Neutral clustered group box inside either the input or output column of a machine card. */
    public record ClusterBox(
                             Namespace groupId,
                             String label,
                             int sortOrder,
                             boolean input,
                             float relX,
                             float relY,
                             float width,
                             float height,
                             List<PortAnchor> ports) {

        public ClusterBox {
            Objects.requireNonNull(groupId, "groupId");
            Objects.requireNonNull(label, "label");
            ports = List.copyOf(ports);
        }
    }

    /** Independent raw/supplement/autoLine/stock/tool supply card (sharp OreUI, never pill/ellipse). */
    public record SourceCardModel(
                                  String nodeId,
                                  StackKey resource,
                                  FactoryPlanSnapshot.SourceKind sourceKind,
                                  double totalRatePerSecond,
                                  long totalOneTimeCount,
                                  int consumerCount,
                                  PortShape shape) {

        public boolean isOneTimeTool() {
            return sourceKind == FactoryPlanSnapshot.SourceKind.tool && totalOneTimeCount > 0L && totalRatePerSecond <= 1e-12;
        }
    }

    /** Resolve the presentation group from the actual AEKey type. */
    public static PresentationGroup resolveGroup(StackKey resource, boolean input, boolean catalyst) {
        if (catalyst) {
            return PresentationGroups.catalyst;
        }
        // DE does not load Cirrus' content registry; map its real AEKey type to
        // the exact builtin item/fluid groups or an ordinary extension group.
        Namespace typeId = resource.contentTypeId();
        if (itemTypeId.equals(typeId)) return PresentationGroups.item;
        if (fluidTypeId.equals(typeId)) return PresentationGroups.fluid;
        return PresentationGroups.extension(typeId);
    }

    /** Maps a {@link PresentationGroup} + content type to its non-color-coded {@link PortShape}. */
    public static PortShape shapeFor(PresentationGroup group, StackKey resource, boolean catalyst) {
        if (catalyst || group.is(PresentationGroups.catalystId)) {
            return PortShape.diamond;
        }
        if (group.is(PresentationGroups.itemId) || itemTypeId.equals(resource.contentTypeId())) {
            return PortShape.square;
        }
        if (group.is(PresentationGroups.fluidId) || fluidTypeId.equals(resource.contentTypeId())) {
            return PortShape.circle;
        }
        String path = (group.id().path() + " " + resource.contentTypeId().path()).toLowerCase(Locale.ROOT);
        if (path.contains("chem") || path.contains("gas") || path.contains("slurry")) {
            return PortShape.hex;
        }
        if (path.contains("infuse") || path.contains("pigment") || path.contains("mana") || path.contains("aspect")) {
            return PortShape.triangle;
        }
        int bucket = Math.floorMod(group.id().toString().hashCode(), 2);
        return bucket == 0 ? PortShape.hex : PortShape.triangle;
    }

    public static String portId(String nodeId, boolean input, StackKey resource) {
        return nodeId + (input ? ":in:" : ":out:") + resource.canonicalKey();
    }

    public static String groupDisplayLabel(PresentationGroup group) {
        String text = group.displayText();
        if (text.isEmpty() || text.startsWith("cirrus.ui.content.cat_")) {
            return switch (group.id().path()) {
                case "item" -> "Item";
                case "fluid" -> "Fluid";
                case "catalyst" -> "Catalyst";
                case "mixed" -> "Mixed";
                default -> group.name();
            };
        }
        return text;
    }
}
