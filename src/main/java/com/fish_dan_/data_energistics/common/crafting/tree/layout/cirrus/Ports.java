/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/** Port positions and material groups inside a card. */
public final class Ports {

    private Ports() {}

    /** Content-type port geometry (v2.4 §2.1 & §5.5). Color always represents source, never type. */
    public enum PortShape {
        square,
        circle,
        hex,
        triangle,
        diamond
    }

    /** Exact anchor for one input/output port inside a machine card or {@link Source}. */
    public record Anchor(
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
                         FactoryPlan.@Nullable SourceKind inlineSourceKind,
                         List<String> sourceOriginKeys) {

        public Anchor {
            Objects.requireNonNull(portId, "portId");
            Objects.requireNonNull(nodeId, "nodeId");
            Objects.requireNonNull(resource, "resource");
            Objects.requireNonNull(groupId, "groupId");
            Objects.requireNonNull(shape, "shape");
            sourceOriginKeys = sourceOriginKeys == null ? List.of() : List.copyOf(sourceOriginKeys);
        }

        public Anchor withRelY(float newRelY) {
            return new Anchor(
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

        public Anchor withConnectionState(boolean isConnected, boolean isMultiSource, List<String> origins) {
            return new Anchor(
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
    public record Cluster(
                          Namespace groupId,
                          String label,
                          int sortOrder,
                          boolean input,
                          float relX,
                          float relY,
                          float width,
                          float height,
                          List<Anchor> ports) {

        public Cluster {
            Objects.requireNonNull(groupId, "groupId");
            Objects.requireNonNull(label, "label");
            ports = List.copyOf(ports);
        }
    }

    /** Independent supply card for a resource or tool. */
    public record Source(
                         String nodeId,
                         StackKey resource,
                         FactoryPlan.SourceKind sourceKind,
                         double totalRatePerSecond,
                         long totalOneTimeCount,
                         int consumerCount,
                         PortShape shape) {

        public boolean isOneTimeTool() {
            return sourceKind == FactoryPlan.SourceKind.tool && totalOneTimeCount > 0L && totalRatePerSecond <= 1e-12;
        }
    }

    public static String portId(String nodeId, boolean input, StackKey resource) {
        return nodeId + (input ? ":in:" : ":out:") + resource.canonicalKey();
    }
}
