package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2FloatMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectList;

/**
 * Layout-only port of the native snapshot contract. Positive values denote present
 * geometry relations, NOT per-second DE rates. Actual exact display amounts stay in
 * CraftingPlanGraph and its edge/port identity mapping.
 */
public record FactoryPlanSnapshot(
                                  ObjectList<FactoryStep> steps, Object2DoubleMap<StackKey> netInputRatesPerSecond,
                                  Object2ObjectMap<StackKey, SourceKind> inputSourceKinds, Object2DoubleMap<StackKey> targetOutputRatesPerSecond,
                                  ObjectList<FactoryByproduct> byproducts) {

    public enum SourceKind {
        rawWorld,
        supplement,
        autoLine,
        stock,
        tool,
        assumed,
        centralizedBus
    }

    public record FactoryStep(String stepId, Object2DoubleMap<StackKey> inputRatesPerSecond,
                              Object2DoubleMap<StackKey> outputRatesPerSecond, Object2FloatMap<StackKey> outputChances,
                              ObjectList<CatalystRequirement> catalysts, Object2ObjectMap<StackKey, ObjectList<FlowLink>> incomingLinks,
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
