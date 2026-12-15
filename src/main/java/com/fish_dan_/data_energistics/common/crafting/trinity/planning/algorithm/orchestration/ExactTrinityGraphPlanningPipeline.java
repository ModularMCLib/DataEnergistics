package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleUnitProofIndex;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicDemandPropagator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.TrinityAcyclicPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteFamily;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteHint;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.assembly.TrinityGraphPlanAssembler;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.assembly.TrinityGraphPlanAssembly;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.TrinityGraphDemandAggregator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.TrinityGraphDemandSolution;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.availability.TrinityUnavailableProducers;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityGraphTopologyAnalyzer;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityPatternVariantExpander;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityStronglyConnectedComponent;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityTransitionEffectCompactor;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphSnapshot;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanQuality;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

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
    private static final int STOCK_ROUTE_SEARCH_STATES = 256;
    private static final int STOCK_ROUTE_ATTEMPTS = 2;

    private final TrinityPatternVariantExpander variantExpander;
    private final TrinityTransitionEffectCompactor effectCompactor;
    private final TrinityGraphTopologyAnalyzer topologyAnalyzer;
    private final TrinityAcyclicDemandPropagator acyclicDemandPropagator;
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
        this.demandAggregator = demandAggregator;
        this.planAssembler = planAssembler;
    }

    @Override
    public TrinityAlgorithmResult<TrinityCraftingPlan> plan(
                                                            TrinityCraftingGraphSnapshot snapshot,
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
            TrinityCraftingGraphSnapshot reachableSnapshot = snapshot.reachableSubgraph(target);
            TrinityAlgorithmResult<TrinityCompiledGraph> compiled = compileExact(
                    reachableSnapshot,
                    target,
                    limits.maxBindingVariants(),
                    limits.maxSccKeys(),
                    control);
            return compiled.successful() ?
                    solveExact(
                            compiled.value(),
                            FastUtilCollections.mapOf(),
                            snapshot.revision(),
                            requestedAmount,
                            quantityMode,
                            inventory,
                            limits,
                            TrinityPlanningMode.FIRST_FEASIBLE,
                            control) :
                    TrinityAlgorithmResult.failure(compiled.diagnostic());
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    @Override
    public TrinityAlgorithmResult<TrinityCompiledGraph> compile(
                                                                TrinityCraftingGraphSnapshot reachableSnapshot,
                                                                AEKey target,
                                                                int maxBindingVariants,
                                                                int maxSccKeys,
                                                                TrinityPlanningControl control) {
        if (maxBindingVariants <= 0 || maxSccKeys <= 0) {
            throw new IllegalArgumentException("A Trinity graph compilation request is incomplete");
        }
        try {
            return compileExact(reachableSnapshot, target, maxBindingVariants, maxSccKeys, control);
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
                                                                        TrinityCraftingGraphSnapshot reachableSnapshot,
                                                                        AEKey target,
                                                                        ObjectList<TrinityPatternVariant> expandedVariants,
                                                                        int maxSccKeys,
                                                                        TrinityPlanningControl control) {
        try {
            return compileExpandedExact(reachableSnapshot, target, expandedVariants, maxSccKeys, control);
        } catch (ArithmeticException exception) {
            return failure(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    ARITHMETIC_OVERFLOW_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass()));
        }
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileExact(
                                                                      TrinityCraftingGraphSnapshot reachableSnapshot,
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
        if (reachableSnapshot.patterns().isEmpty()) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TARGET_ABSENT_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.TARGET, target));
        }
        TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expanded = this.variantExpander.expand(
                reachableSnapshot,
                maxBindingVariants,
                control);
        if (!expanded.successful()) {
            return TrinityAlgorithmResult.failure(expanded.diagnostic());
        }
        return compileExpandedExact(reachableSnapshot, target, expanded.value(), maxSccKeys, control);
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileExpandedExact(
                                                                              TrinityCraftingGraphSnapshot reachableSnapshot,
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
        if (reachableSnapshot.patterns().isEmpty()) {
            return failure(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    TARGET_ABSENT_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.TARGET, target));
        }
        TrinitySameItemPolicy sameItemPolicy = reachableSnapshot.sameItemPolicy(target);
        ObjectList<TrinityPatternVariant> normalizedVariants = expandedVariants.stream()
                .map(variant -> variant.normalized(sameItemPolicy))
                .collect(ObjectArrayList.toList());
        ObjectList<TrinityPatternVariant> compacted = this.effectCompactor.compact(normalizedVariants);
        control.beginProgressPhase(TrinityPlanningProgressPhase.ANALYZING_TOPOLOGY, 0);
        TrinityAlgorithmResult<TrinityCraftingTopology> analyzed = this.topologyAnalyzer.analyze(
                reachableSnapshot,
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
        boolean reachableCycle = hasReachableCycle(analyzed.value(), targetComponent);
        // The topology starts with every distinct snapshot key. Only aliases can change this projection.
        ObjectList<AEKey> relevantInventoryKeys = sameItemPolicy.isEmpty() ? reachableSnapshot.keys() :
                sameItemPolicy.normalizeKeys(reachableSnapshot.keys()).stream()
                        .filter(analyzed.value().componentByKey()::containsKey)
                        .collect(ObjectArrayList.toList());
        return TrinityAlgorithmResult.success(new TrinityCompiledGraph(
                target,
                reachableSnapshot.patterns().stream().map(TrinityCraftingGraphPattern::identity).collect(ObjectArrayList.toList()),
                expandedVariants.size(),
                compacted,
                analyzed.value(),
                targetComponent,
                reachableCycle,
                relevantInventoryKeys,
                sameItemPolicy,
                FastUtilCollections.mapOf(),
                TrinityCycleUnitProofIndex.empty(),
                Int2ObjectMaps.emptyMap()));
    }

    @Override
    public TrinityAlgorithmResult<TrinityCraftingPlan> solve(
                                                             TrinityCompiledGraph compiled,
                                                             Object2ObjectMap<AEKey, TrinityAcyclicRouteHint> routeHints,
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
                    compiled,
                    routeHints,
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
                                                                   TrinityCompiledGraph compiled,
                                                                   Object2ObjectMap<AEKey, TrinityAcyclicRouteHint> routeHints,
                                                                   long catalogRevision,
                                                                   BigInteger requestedAmount,
                                                                   CraftingQuantityMode quantityMode,
                                                                   TrinityPlanningInventory inventory,
                                                                   TrinityPlanningLimits limits,
                                                                   TrinityPlanningMode mode,
                                                                   TrinityPlanningControl control) {
        inventory = inventory.normalized(compiled.sameItemPolicy());
        long startedNanos = System.nanoTime();
        Optional<TrinityGraphPlanAssembly> stockedRoute = compiled.reachableCycle() &&
                mode == TrinityPlanningMode.FIRST_FEASIBLE &&
                quantityMode == CraftingQuantityMode.NET_NEW ?
                        tryStockedRoute(compiled, requestedAmount, inventory, limits, control) :
                        Optional.empty();
        // Requests for a cycle's own output keep the cycle solver's seed diagnostics.
        boolean unreachable = stockedRoute.isEmpty() && compiled.reachableCycle() && quantityMode == CraftingQuantityMode.NET_NEW &&
                !compiled.topology().components().get(compiled.targetComponent()).cyclic() &&
                TrinityUnavailableProducers.provesTargetUnreachable(
                        compiled.topology(), compiled.variants(), inventory, compiled.target(), control);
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
        TrinityAlgorithmResult<TrinityGraphPlanAssembly> assembled = stockedRoute.isPresent() ?
                TrinityAlgorithmResult.success(stockedRoute.orElseThrow()) : compiled.reachableCycle() ?
                        solveWithCycles(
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
                                routeHints,
                                compiled.target(),
                                requestedAmount,
                                quantityMode,
                                inventory,
                                limits,
                                mode,
                                control);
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

    private Optional<TrinityGraphPlanAssembly> tryStockedRoute(
                                                               TrinityCompiledGraph compiled,
                                                               BigInteger requestedAmount,
                                                               TrinityPlanningInventory inventory,
                                                               TrinityPlanningLimits limits,
                                                               TrinityPlanningControl control) {
        AEKey target = compiled.target();
        var producers = compiled.topology().variantsByOutputKey();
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
                if (stopState(control) != StopState.RUNNING) return Optional.empty();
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
            if (selected.isEmpty() || stockedInputs.isEmpty() && selected.size() == compiled.variants().size()) {
                return Optional.empty();
            }
            var variants = new ObjectArrayList<>(selected);
            var analyzed = this.topologyAnalyzer.analyzeVariants(variants, stockedInputs, limits.maxSccKeys(), control);
            if (!analyzed.successful()) return Optional.empty();
            var topology = analyzed.value();
            if (hasReachableCycle(topology, topology.componentByKey().getInt(target))) return Optional.empty();
            var solved = this.acyclicDemandPropagator.tryStockedRoute(
                    topology, variants, target, requestedAmount, inventory, stockedInputs, control);
            if (solved.successful()) {
                var plan = solved.value();
                control.recordRouteStates(plan.statesVisited());
                return Optional.of(this.planAssembler.assembleAcyclic(plan.withQuality(TrinityPlanQuality.VERIFIED_FEASIBLE)));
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

    private TrinityAlgorithmResult<TrinityGraphPlanAssembly> solveWithCycles(
                                                                             TrinityCompiledGraph compiled,
                                                                             BigInteger requestedAmount,
                                                                             CraftingQuantityMode quantityMode,
                                                                             TrinityPlanningInventory inventory,
                                                                             TrinityPlanningLimits limits,
                                                                             TrinityPlanningMode mode,
                                                                             TrinityPlanningControl control) {
        TrinityAlgorithmResult<TrinityGraphDemandSolution> solved = this.demandAggregator.aggregate(
                compiled.topology(),
                compiled.target(),
                requestedAmount,
                quantityMode,
                inventory,
                limits,
                mode,
                control,
                compiled.cycleUnitProofs().byReservoir(),
                compiled.cycleMipTemplates());
        return solved.successful() ?
                this.planAssembler.assembleDemand(compiled.target(), compiled.topology(), solved.value()) :
                TrinityAlgorithmResult.failure(solved.diagnostic());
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

    private static boolean hasReachableCycle(TrinityCraftingTopology topology, int targetComponent) {
        var pending = new IntArrayFIFOQueue();
        IntSet visited = new IntOpenHashSet();
        pending.enqueue(targetComponent);
        while (!pending.isEmpty()) {
            int componentIndex = pending.dequeueInt();
            if (!visited.add(componentIndex)) {
                continue;
            }
            TrinityStronglyConnectedComponent component = topology.components().get(componentIndex);
            if (component.cyclic()) {
                return true;
            }
            var predecessors = component.predecessorIndexes();
            for (int i = 0; i < predecessors.size(); i++) {
                pending.enqueue(predecessors.getInt(i));
            }
        }
        return false;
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
