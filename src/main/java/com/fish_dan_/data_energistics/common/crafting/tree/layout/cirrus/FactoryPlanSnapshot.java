package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import java.util.List;
import java.util.Map;

/**
 * Layout-only port of the native snapshot contract. Positive values denote present
 * geometry relations, NOT per-second DE rates. Actual exact display amounts stay in
 * CraftingPlanGraph and its edge/port identity mapping.
 */
public record FactoryPlanSnapshot(
                                  List<FactoryStep> steps, Map<StackKey, Double> netInputRatesPerSecond,
                                  Map<StackKey, SourceKind> inputSourceKinds, Map<StackKey, Double> targetOutputRatesPerSecond,
                                  List<FactoryByproduct> byproducts) {

    public enum SourceKind {
        rawWorld,
        supplement,
        autoLine,
        stock,
        tool,
        assumed,
        centralizedBus
    }

    public record FactoryStep(String stepId, Map<StackKey, Double> inputRatesPerSecond,
                              Map<StackKey, Double> outputRatesPerSecond, Map<StackKey, Float> outputChances,
                              List<CatalystRequirement> catalysts, Map<StackKey, List<FlowLink>> incomingLinks,
                              double utilization, boolean bottleneck) {}

    public record FlowLink(String fromNodeId, boolean fromSourceCard, double ratePerSecond, boolean byproduct) {}

    public record CatalystRequirement(StackKey resource, long perMachine, long totalNeeded, long owned, long toBuild) {}

    public record FactoryByproduct(StackKey resource, double ratePerSecond, ByproductPolicy policy, String producerStepId, boolean blocked) {}

    public static String sourceNodeId(StackKey resource) {
        return "src:" + resource.canonicalKey();
    }

    public static boolean isSourceNodeId(String nodeId) {
        return nodeId != null && nodeId.startsWith("src:");
    }
}
