package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicDemandPropagator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityGraphTopologyAnalyzer;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanQuality;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.math.BigInteger;
import java.util.Optional;

/** Searches for a bounded acyclic route through stocked cut points before invoking the cycle solver. */
public final class TrinityStockedRouteSearch {

    private static final int STOCK_ROUTE_SEARCH_STATES = 256;
    private static final int STOCK_ROUTE_ATTEMPTS = 2;

    private final TrinityGraphTopologyAnalyzer topologyAnalyzer;
    private final TrinityAcyclicDemandPropagator acyclicDemandPropagator;

    public TrinityStockedRouteSearch(TrinityGraphTopologyAnalyzer topologyAnalyzer,
                                     TrinityAcyclicDemandPropagator acyclicDemandPropagator) {
        this.topologyAnalyzer = topologyAnalyzer;
        this.acyclicDemandPropagator = acyclicDemandPropagator;
    }

    /** Returns only a verified net-new route. An empty result leaves the complete graph available for fallback. */
    public Optional<TrinityAcyclicPlan> find(TrinityCraftingTopology graph, int variantCount, AEKey target,
                                             BigInteger requestedAmount, TrinityPlanningInventory inventory,
                                             TrinityPlanningLimits limits, TrinityPlanningControl control) {
        var producers = graph.variantsByOutputKey();
        var requireProducers = new ObjectOpenHashSet<AEKey>();
        int routeLimit = Math.min(limits.maxScheduleStates(), STOCK_ROUTE_SEARCH_STATES);
        for (int attempt = 0; attempt < STOCK_ROUTE_ATTEMPTS; attempt++) {
            var selected = new ObjectLinkedOpenHashSet<TrinityPatternVariant>();
            var expanded = new ObjectOpenHashSet<AEKey>();
            var stockedInputs = new ObjectOpenHashSet<AEKey>();
            var pending = new ObjectArrayFIFOQueue<AEKey>();
            pending.enqueue(target);
            expanded.add(target);
            while (!pending.isEmpty()) {
                if (control.cancellationRequested() || control.deadlineExceeded()) return Optional.empty();
                AEKey key = pending.dequeue();
                for (TrinityPatternVariant variant : producers.getOrDefault(key, ObjectList.of())) {
                    if (!selected.add(variant)) continue;
                    if (selected.size() > routeLimit) return Optional.empty();
                    for (var input : variant.inputs().object2ObjectEntrySet()) {
                        AEKey inputKey = input.getKey();
                        if (expanded.contains(inputKey) || !producers.containsKey(inputKey)) continue;
                        if (!requireProducers.contains(inputKey) && inventory.covers(inputKey, input.getValue())) {
                            stockedInputs.add(inputKey);
                        } else {
                            stockedInputs.remove(inputKey);
                            expanded.add(inputKey);
                            pending.enqueue(inputKey);
                        }
                    }
                }
            }
            if (selected.isEmpty() || stockedInputs.isEmpty() && selected.size() == variantCount) {
                return Optional.empty();
            }
            var variants = new ObjectArrayList<>(selected);
            var analyzed = this.topologyAnalyzer.analyzeVariants(variants, stockedInputs, limits.maxSccKeys(), control);
            if (!analyzed.successful()) return Optional.empty();
            var topology = analyzed.value();
            if (TrinityTargetReachability.hasReachableCycle(topology, topology.componentByKey().getInt(target))) return Optional.empty();
            var solved = this.acyclicDemandPropagator.tryStockedRoute(
                    topology, variants, target, requestedAmount, inventory, stockedInputs, control);
            if (solved.successful()) {
                var plan = solved.value();
                control.recordRouteStates(plan.statesVisited());
                return Optional.of(plan.withQuality(TrinityPlanQuality.VERIFIED_FEASIBLE));
            }
            var partial = solved.diagnostic().partialPlan();
            if (solved.diagnostic().code() != TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT || partial.isEmpty()) {
                return Optional.empty();
            }
            stockedInputs.retainAll(partial.orElseThrow().inputRequirements().keySet());
            if (stockedInputs.isEmpty()) return Optional.empty();
            // The first pass can identify a shared or scaled demand that one firing's stock check cannot see.
            requireProducers.addAll(stockedInputs);
        }
        return Optional.empty();
    }
}
