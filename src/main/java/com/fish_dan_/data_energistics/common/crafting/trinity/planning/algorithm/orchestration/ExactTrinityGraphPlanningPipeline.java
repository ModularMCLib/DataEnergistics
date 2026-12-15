package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleProofs;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicDemandPropagator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteFamily;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteHint;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.assembly.TrinityGraphPlanAssembler;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.assembly.TrinityGraphPlanAssembly;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.TrinityGraphDemandAggregator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.TrinityGraphDemandSolution;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search.TrinityStockedRouteSearch;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search.TrinityTargetReachability;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityGraphTopologyAnalyzer;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityPatternVariantExpander;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityTransitionEffectCompactor;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinitySubstage;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.Optional;

/**
 * Coordinates graph expansion, topology analysis, demand solving, and final plan assembly at one exact boundary.
 */
final class ExactTrinityGraphPlanningPipeline implements TrinityGraphPlanningPipeline {

    private static final String ARITHMETIC_OVERFLOW_KEY = "gui.data_energistics.trinity_planning.diagnostic.arithmetic_overflow";
    private static final String TARGET_ABSENT_KEY = "gui.data_energistics.trinity_planning.diagnostic.target_absent";
    private static final String CANCELLED_KEY = "gui.data_energistics.trinity_planning.diagnostic.cancelled";
    private static final String TIMEOUT_KEY = "gui.data_energistics.trinity_planning.diagnostic.timeout";

    private final TrinityPatternVariantExpander variantExpander;
    private final TrinityTransitionEffectCompactor effectCompactor;
    private final TrinityGraphTopologyAnalyzer topologyAnalyzer;
    private final TrinityAcyclicDemandPropagator acyclicDemandPropagator;
    private final TrinityStockedRouteSearch stockedRouteSearch;
    private final TrinityGraphDemandAggregator demandAggregator;
    private final TrinityGraphPlanAssembler planAssembler;

    ExactTrinityGraphPlanningPipeline(TrinityPatternVariantExpander variantExpander,
                                      TrinityTransitionEffectCompactor effectCompactor,
                                      TrinityGraphTopologyAnalyzer topologyAnalyzer,
                                      TrinityAcyclicDemandPropagator acyclicDemandPropagator,
                                      TrinityGraphDemandAggregator demandAggregator,
                                      TrinityGraphPlanAssembler planAssembler) {
        this.variantExpander = variantExpander;
        this.effectCompactor = effectCompactor;
        this.topologyAnalyzer = topologyAnalyzer;
        this.acyclicDemandPropagator = acyclicDemandPropagator;
        this.stockedRouteSearch = new TrinityStockedRouteSearch(topologyAnalyzer, acyclicDemandPropagator);
        this.demandAggregator = demandAggregator;
        this.planAssembler = planAssembler;
    }

    @Override
    public TrinityAlgorithmResult<TrinityCraftingPlan> plan(
                                                            TrinityCraftingGraph catalog,
                                                            AEKey target,
                                                            BigInteger requestedAmount,
                                                            CraftingQuantityMode quantityMode,
                                                            TrinityPlanningInventory inventory,
                                                            TrinityPlanningLimits limits,
                                                            TrinityPlanningControl control) {
        if (requestedAmount.signum() <= 0) {
            throw new IllegalArgumentException("A Trinity graph planning request is incomplete");
        }
        try {
            StopState initialState = stopState(control);
            if (initialState == StopState.CANCELLED) {
                return cancelled();
            }
            if (initialState == StopState.DEADLINE_EXCEEDED) {
                return deadlineExceeded();
            }
            control.beginProgressPhase(TrinityPlanningProgressPhase.REACHABLE_SUBGRAPH, 0);
            TrinityCraftingGraph reachableGraph = catalog.reachableSubgraph(target);
            TrinityAlgorithmResult<TrinityCompiledGraph> compiled = compileExact(
                    reachableGraph,
                    target,
                    limits.maxBindingVariants(),
                    limits.maxSccKeys(),
                    control);
            if (!compiled.successful()) return TrinityAlgorithmResult.failure(compiled.diagnostic());
            control.beginProgressPhase(TrinityPlanningProgressPhase.SOLVING_BOUNDED, limits.maxScheduleStates());
            return solveExact(
                    new TrinityCompiledGraphProofView(compiled.value(), FastUtilCollections.mapOf(), null),
                    catalog.revision(),
                    requestedAmount,
                    quantityMode,
                    inventory,
                    limits,
                    TrinityPlanningMode.FIRST_FEASIBLE,
                    control);
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    @Override
    public TrinityAlgorithmResult<TrinityCompiledGraph> compile(
                                                                TrinityCraftingGraph reachableGraph,
                                                                AEKey target,
                                                                int maxBindingVariants,
                                                                int maxSccKeys,
                                                                TrinityPlanningControl control) {
        if (maxBindingVariants <= 0 || maxSccKeys <= 0) {
            throw new IllegalArgumentException("A Trinity graph compilation request is incomplete");
        }
        try {
            return compileExact(reachableGraph, target, maxBindingVariants, maxSccKeys, control);
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    @Override
    public TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expandPattern(
                                                                                   TrinityCraftingGraphPattern pattern,
                                                                                   int maxBindingVariants,
                                                                                   TrinityPlanningControl control) {
        return this.variantExpander.expandPattern(pattern, maxBindingVariants, control);
    }

    @Override
    public TrinityAlgorithmResult<TrinityCompiledGraph> compileExpanded(
                                                                        TrinityCraftingGraph reachableGraph,
                                                                        AEKey target,
                                                                        ObjectList<TrinityPatternVariant> expandedVariants,
                                                                        int maxSccKeys,
                                                                        TrinityPlanningControl control) {
        try {
            return compileExpandedExact(reachableGraph, target, expandedVariants, maxSccKeys, control);
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileExact(
                                                                      TrinityCraftingGraph reachableGraph,
                                                                      AEKey target,
                                                                      int maxBindingVariants,
                                                                      int maxSccKeys,
                                                                      TrinityPlanningControl control) {
        StopState state = stopState(control);
        if (state == StopState.CANCELLED) {
            return cancelled();
        }
        if (state == StopState.DEADLINE_EXCEEDED) {
            return deadlineExceeded();
        }
        if (reachableGraph.patterns().isEmpty()) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TARGET_ABSENT_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.TARGET, target));
        }
        control.beginProgressPhase(TrinityPlanningProgressPhase.EXPANDING_PATTERNS, 0);
        TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expanded = this.variantExpander.expand(
                reachableGraph,
                maxBindingVariants,
                control);
        if (!expanded.successful()) {
            return TrinityAlgorithmResult.failure(expanded.diagnostic());
        }
        control.beginProgressPhase(TrinityPlanningProgressPhase.COMPACTING_VARIANTS, 0);
        return compileExpandedExact(reachableGraph, target, expanded.value(), maxSccKeys, control);
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileExpandedExact(
                                                                              TrinityCraftingGraph reachableGraph,
                                                                              AEKey target,
                                                                              ObjectList<TrinityPatternVariant> expandedVariants,
                                                                              int maxSccKeys,
                                                                              TrinityPlanningControl control) {
        StopState state = stopState(control);
        if (state == StopState.CANCELLED) {
            return cancelled();
        }
        if (state == StopState.DEADLINE_EXCEEDED) {
            return deadlineExceeded();
        }
        if (reachableGraph.patterns().isEmpty()) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TARGET_ABSENT_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.TARGET, target));
        }
        TrinitySameItemPolicy sameItemPolicy = reachableGraph.sameItemPolicy(target);
        ObjectList<TrinityPatternVariant> compacted = this.effectCompactor.compact(expandedVariants, sameItemPolicy);
        control.beginProgressPhase(TrinityPlanningProgressPhase.ANALYZING_TOPOLOGY, 0);
        TrinityAlgorithmResult<TrinityCraftingTopology> analyzed = this.topologyAnalyzer.analyze(
                reachableGraph,
                compacted,
                maxSccKeys,
                control);
        if (!analyzed.successful()) {
            return TrinityAlgorithmResult.failure(analyzed.diagnostic());
        }
        if (!analyzed.value().componentByKey().containsKey(target)) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TARGET_ABSENT_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.TARGET, target));
        }

        int targetComponent = analyzed.value().componentByKey().getInt(target);
        boolean reachableCycle = TrinityTargetReachability.hasReachableCycle(analyzed.value(), targetComponent);
        // The topology starts with every distinct catalog key. Only aliases can change this projection.
        ObjectList<AEKey> relevantInventoryKeys = sameItemPolicy.isEmpty() ? reachableGraph.keys() :
                sameItemPolicy.normalizeKeys(reachableGraph.keys()).stream()
                        .filter(analyzed.value().componentByKey()::containsKey)
                        .collect(ObjectArrayList.toList());
        return TrinityAlgorithmResult.success(new TrinityCompiledGraph(
                target,
                reachableGraph.patterns().stream().map(TrinityCraftingGraphPattern::identity).collect(ObjectArrayList.toList()),
                expandedVariants.size(),
                compacted,
                analyzed.value(),
                new TrinityTargetReachability(analyzed.value(), compacted),
                targetComponent,
                reachableCycle,
                relevantInventoryKeys,
                sameItemPolicy,
                FastUtilCollections.mapOf()));
    }

    @Override
    public TrinityAlgorithmResult<TrinityCraftingPlan> solve(
                                                             TrinityCompiledGraphProofView request,
                                                             long catalogRevision,
                                                             BigInteger requestedAmount,
                                                             CraftingQuantityMode quantityMode,
                                                             TrinityPlanningInventory inventory,
                                                             TrinityPlanningLimits limits,
                                                             TrinityPlanningMode mode,
                                                             TrinityPlanningControl control) {
        if (catalogRevision < 0L || requestedAmount.signum() <= 0) {
            throw new IllegalArgumentException("A Trinity compiled graph solve request is incomplete");
        }
        try {
            return solveExact(
                    request,
                    catalogRevision,
                    requestedAmount,
                    quantityMode,
                    inventory,
                    limits,
                    mode,
                    control);
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    private TrinityAlgorithmResult<TrinityCraftingPlan> solveExact(
                                                                   TrinityCompiledGraphProofView request,
                                                                   long catalogRevision,
                                                                   BigInteger requestedAmount,
                                                                   CraftingQuantityMode quantityMode,
                                                                   TrinityPlanningInventory inventory,
                                                                   TrinityPlanningLimits limits,
                                                                   TrinityPlanningMode mode,
                                                                   TrinityPlanningControl control) {
        var compiled = request.structure();
        inventory = inventory.normalized(compiled.sameItemPolicy());
        long startedNanos = System.nanoTime();
        var timing = control.breakdown();
        long started = timing.start();
        Optional<TrinityGraphPlanAssembly> stockedRoute = compiled.reachableCycle() &&
                mode == TrinityPlanningMode.FIRST_FEASIBLE &&
                quantityMode == CraftingQuantityMode.NET_NEW ?
                        this.stockedRouteSearch.find(compiled.topology(), compiled.variants().size(), compiled.target(),
                                requestedAmount, inventory, limits, control).map(this.planAssembler::assembleAcyclic) :
                        Optional.empty();
        timing.record(TrinitySubstage.STOCK_ROUTE, started);
        started = timing.start();
        // Requests for a cycle's own output keep the cycle solver's seed diagnostics.
        boolean unreachable = stockedRoute.isEmpty() && compiled.reachableCycle() && quantityMode == CraftingQuantityMode.NET_NEW &&
                !compiled.topology().components().get(compiled.targetComponent()).cyclic() &&
                compiled.reachability().provesTargetUnreachable(inventory, compiled.target(), control, request.cycleProofs() != null);
        timing.record(TrinitySubstage.REACH_CHECK, started);
        StopState state = stopState(control);
        if (state == StopState.CANCELLED) {
            return cancelled();
        }
        if (state == StopState.DEADLINE_EXCEEDED) {
            return deadlineExceeded();
        }
        if (unreachable) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT.translationKey,
                    FastUtilCollections.mapOf(
                            TrinityDiagnosticField.TARGET, compiled.target(),
                            TrinityDiagnosticField.REQUIRED, requestedAmount));
        }
        started = timing.start();
        TrinityAlgorithmResult<TrinityGraphPlanAssembly> assembled = stockedRoute.isPresent() ?
                TrinityAlgorithmResult.success(stockedRoute.orElseThrow()) : compiled.reachableCycle() ?
                        solveWithCycles(
                                request.cycleProofs(),
                                compiled,
                                requestedAmount,
                                quantityMode,
                                inventory,
                                limits,
                                mode,
                                control) :
                        solveAcyclic(
                                compiled.topology(),
                                compiled.variants(),
                                compiled.routeFamilies(),
                                request.routeHints(),
                                compiled.target(),
                                requestedAmount,
                                quantityMode,
                                inventory,
                                limits,
                                mode,
                                control);
        timing.record(TrinitySubstage.ROUTES, started);
        if (!assembled.successful()) {
            return TrinityAlgorithmResult.failure(assembled.diagnostic());
        }
        control.beginProgressPhase(TrinityPlanningProgressPhase.ASSEMBLING_PLAN, 0);
        TrinityCraftingPlan plan = this.planAssembler.finalizePlan(
                new TrinityGraphPlanContext(
                        catalogRevision,
                        compiled.target(),
                        requestedAmount,
                        quantityMode,
                        compiled.variants(),
                        compiled.topology(),
                        compiled.sameItemPolicy(),
                        startedNanos),
                assembled.value());
        return TrinityAlgorithmResult.success(plan);
    }

    private TrinityAlgorithmResult<TrinityGraphPlanAssembly> solveWithCycles(
                                                                             @Nullable TrinityCycleProofs cycleProofs,
                                                                             TrinityCompiledGraph compiled,
                                                                             BigInteger requestedAmount,
                                                                             CraftingQuantityMode quantityMode,
                                                                             TrinityPlanningInventory inventory,
                                                                             TrinityPlanningLimits limits,
                                                                             TrinityPlanningMode mode,
                                                                             TrinityPlanningControl control) {
        var timing = control.breakdown();
        long started = timing.start();
        TrinityAlgorithmResult<TrinityGraphDemandSolution> solved = this.demandAggregator.aggregate(
                compiled.topology(),
                compiled.target(),
                requestedAmount,
                quantityMode,
                inventory,
                limits,
                mode,
                control,
                cycleProofs);
        timing.record(TrinitySubstage.DEMAND, started);
        started = timing.start();
        var result = solved.successful() ?
                this.planAssembler.assembleDemand(compiled.target(), compiled.topology(), solved.value(), timing) :
                TrinityAlgorithmResult.<TrinityGraphPlanAssembly>failure(solved.diagnostic());
        timing.record(TrinitySubstage.SCHEDULE, started);
        return result;
    }

    private TrinityAlgorithmResult<TrinityGraphPlanAssembly> solveAcyclic(
                                                                          TrinityCraftingTopology topology,
                                                                          ObjectList<TrinityPatternVariant> variants,
                                                                          Object2ObjectMap<AEKey, TrinityAcyclicRouteFamily> routeFamilies,
                                                                          Object2ObjectMap<AEKey, TrinityAcyclicRouteHint> routeHints,
                                                                          AEKey target,
                                                                          BigInteger requestedAmount,
                                                                          CraftingQuantityMode quantityMode,
                                                                          TrinityPlanningInventory inventory,
                                                                          TrinityPlanningLimits limits,
                                                                          TrinityPlanningMode mode,
                                                                          TrinityPlanningControl control) {
        int recordedRouteStates = control.recordedRouteStates();
        TrinityAlgorithmResult<TrinityAcyclicPlan> propagated = this.acyclicDemandPropagator.propagate(
                topology,
                variants,
                routeFamilies,
                routeHints,
                target,
                requestedAmount,
                quantityMode,
                inventory,
                limits.maxScheduleStates(),
                mode,
                control);
        if (!propagated.successful()) {
            return TrinityAlgorithmResult.failure(propagated.diagnostic());
        }
        int optimizerStates = Math.subtractExact(control.recordedRouteStates(), recordedRouteStates);
        if (optimizerStates == 0) {
            control.recordRouteStates(propagated.value().statesVisited());
        }
        return TrinityAlgorithmResult.success(this.planAssembler.assembleAcyclic(propagated.value()));
    }

    private static StopState stopState(TrinityPlanningControl control) {
        if (control.cancellationRequested()) {
            return StopState.CANCELLED;
        }
        return control.deadlineExceeded() ? StopState.DEADLINE_EXCEEDED : StopState.RUNNING;
    }

    private static <T> TrinityAlgorithmResult<T> cancelled() {
        return failure(
                TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED,
                CANCELLED_KEY,
                FastUtilCollections.mapOf());
    }

    private static <T> TrinityAlgorithmResult<T> deadlineExceeded() {
        return failure(
                TrinityPlanningDiagnosticCode.MIP_TIMEOUT,
                TIMEOUT_KEY,
                FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.GRAPH));
    }

    private static <T> TrinityAlgorithmResult<T> failure(
                                                         TrinityPlanningDiagnosticCode code,
                                                         String translationKey,
                                                         Object2ObjectMap<TrinityDiagnosticField, Object> metadata) {
        return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                code,
                Component.translatable(translationKey),
                metadata));
    }

    private enum StopState {
        RUNNING,
        CANCELLED,
        DEADLINE_EXCEEDED
    }
}
