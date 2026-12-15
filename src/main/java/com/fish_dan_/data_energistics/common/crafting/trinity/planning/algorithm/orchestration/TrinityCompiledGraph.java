package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteFamily;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search.TrinityTargetReachability;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectList;

/**
 * Immutable revision-independent structure reused while quantities and relevant inventory change.
 *
 * @param target                requested graph target
 * @param patternIdentities     complete ordered semantics of the target-reachable patterns
 * @param expandedVariantCount  total binding variants before strict transition-effect compaction
 * @param variants              immutable expanded binding variants
 * @param topology              immutable SCC partition and condensation topology
 * @param reachability          relaxed reachability hints for this exact set of transitions
 * @param targetComponent       component containing the requested target
 * @param reachableCycle        whether an upstream component reachable from the target is cyclic
 * @param relevantInventoryKeys exact deterministic inventory projection read by demand solving
 * @param sameItemPolicy        request-local logical item-domain projection
 * @param routeFamilies         quantity-independent DAG producer families
 */
public record TrinityCompiledGraph(
                                   AEKey target,
                                   ObjectList<TrinityPatternIdentity> patternIdentities,
                                   int expandedVariantCount,
                                   ObjectList<TrinityPatternVariant> variants,
                                   TrinityCraftingTopology topology,
                                   TrinityTargetReachability reachability,
                                   int targetComponent,
                                   boolean reachableCycle,
                                   ObjectList<AEKey> relevantInventoryKeys,
                                   TrinitySameItemPolicy sameItemPolicy,
                                   Object2ObjectMap<AEKey, TrinityAcyclicRouteFamily> routeFamilies) {

    /** Rebind only the request root. All component and producer indexes belong to the same semantic graph. */
    public TrinityCompiledGraph forTarget(AEKey output) {
        if (target.equals(output)) return this;
        int index = topology.componentByKey().getOrDefault(output, -1);
        if (index < 0) throw new IllegalArgumentException("Target is absent from the compiled graph");
        return new TrinityCompiledGraph(output, patternIdentities, expandedVariantCount, variants, topology, reachability, index,
                TrinityTargetReachability.hasReachableCycle(topology, index), relevantInventoryKeys, sameItemPolicy, routeFamilies);
    }

    public TrinityCompiledGraph withRouteFamilies(Object2ObjectMap<AEKey, TrinityAcyclicRouteFamily> families) {
        return new TrinityCompiledGraph(target, patternIdentities, expandedVariantCount, variants, topology, reachability, targetComponent,
                reachableCycle, relevantInventoryKeys, sameItemPolicy, families);
    }
}
