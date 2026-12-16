package com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningSession;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteFamily;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteHint;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.TrinityCompiledGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.TrinityCompiledGraphProofView;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.TrinityGraphPlanningPipeline;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.TrinityTerminalExtension;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanningStatistics;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgress;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressMeasure;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressReporter;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinitySubstage;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.planning.ReusableToolBudget;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.math.BigInteger;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Executes target planning through retained structure and transient request-coalescing layers.
 * <p>
 * Quantity and inventory remain request-local and no completed executable plan is retained.
 */
public final class TrinityPlanningComputation {

    // Each probe hashes the remaining semantic publication list. Bound that work on a cold linear chain.
    private static final int MAX_UPSTREAM_PROBES = 8;

    /**
     * Creates a planning computation from an owned cache and the exact graph pipeline.
     *
     * @param cache    server-lifetime shared computation cache
     * @param pipeline stateless compile and solve pipeline
     * @return planning computation entry point
     */
    public static TrinityPlanningComputation create(
                                                    TrinityComputationCache cache,
                                                    TrinityGraphPlanningPipeline pipeline) {
        return new TrinityPlanningComputation(cache, pipeline, System::nanoTime);
    }

    private final TrinityComputationCache cache;
    private final TrinityGraphPlanningPipeline pipeline;
    private final LongSupplier nanoClock;

    TrinityPlanningComputation(
                               TrinityComputationCache cache,
                               TrinityGraphPlanningPipeline pipeline,
                               LongSupplier nanoClock) {
        this.cache = cache;
        this.pipeline = pipeline;
        this.nanoClock = nanoClock;
    }

    /**
     * Enters the cache layers on the current accepted planner worker without submitting nested work.
     *
     * @param input immutable pure-planning input
     * @return algorithm result and selected cache path
     * @throws InterruptedException when this worker is interrupted while waiting for a shared calculation
     * @throws ExecutionException   when a shared bottom calculation fails
     */
    public TrinityPlanningComputationResult calculate(TrinityPlanningInput input,
                                                      TrinityPlanningProgressReporter progress)
                                                                                                throws InterruptedException, ExecutionException {
        long started = this.nanoClock.getAsLong();
        TrinityPlanningSession session = TrinityPlanningSession.create(() -> false, this.nanoClock,
                TimeUnit.MILLISECONDS.toNanos(input.limits().planningBudgetMs()), progress);
        try {
            var reachable = reachableGraph(input, progress);
            if (!reachable.value().hasLifetimeRules()) {
                return calculateMaterial(input, progress, session, started, reachable);
            }
            var budget = new ReusableToolBudget(reachable.value(), input.inventory());
            if (budget.isEmpty()) return calculateMaterial(input, progress, session, started, reachable);
            var inventory = budget.planningInventory();
            var reservations = new Object2ObjectLinkedOpenHashMap<AEKey, BigInteger>();
            long chargedStates = 0L;
            while (chargedStates < input.limits().maxScheduleStates()) {
                var material = new TrinityPlanningInput(input.gridScope(), budget.reserve(input.graph(), reservations),
                        input.target(), input.requestedAmount(), input.quantityMode(), inventory, input.limits());
                var result = calculateMaterial(material, progress, session, started,
                        material.graph() == input.graph() ? reachable : reachableGraph(material, progress));
                if (!result.result().successful()) return new TrinityPlanningComputationResult(result.result(),
                        result.cachePath(), elapsedSince(started), result.cacheStatistics());
                var plan = result.result().value();
                boolean changed = false;
                for (var entry : budget.requiredTools(plan).entrySet()) {
                    if (entry.getValue().compareTo(reservations.getOrDefault(entry.getKey(), BigInteger.ONE)) > 0) {
                        reservations.put(entry.getKey(), entry.getValue());
                        changed = true;
                    }
                }
                if (!changed) {
                    long elapsed = elapsedSince(started);
                    var stats = plan.statistics().withRequestMetrics(elapsed, elapsed, session.mipNanos(),
                            session.solverPasses(), session.solverModels(), session.jointStates(), session.routeStates());
                    plan = plan.withPhysicalInitialInputs(budget.physicalInputs(plan.initialExpectedInputs())).withPlanningStatistics(stats);
                    return new TrinityPlanningComputationResult(TrinityAlgorithmResult.success(plan), result.cachePath(),
                            elapsed, result.cacheStatistics());
                }
                chargedStates += Math.max(1, plan.statistics().scheduleStates());
            }
            return new TrinityPlanningComputationResult(TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.ORDER_SEARCH_LIMIT,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.search_limit"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.REUSABLE_CAPACITY, TrinityDiagnosticField.STATES, chargedStates))), PlanningCachePath.MISS);
        } catch (ReusableToolBudget.Unsupported unsupported) {
            return new TrinityPlanningComputationResult(TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.UNSUPPORTED_PATTERN,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.unsupported_pattern"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.REUSABLE_CAPACITY, TrinityDiagnosticField.REASON, unsupported.getMessage()))), PlanningCachePath.MISS);
        }
    }

    private TrinityComputationValue<TrinityCraftingGraph> reachableGraph(
                                                                         TrinityPlanningInput input,
                                                                         TrinityPlanningProgressReporter progress)
                                                                                                                   throws InterruptedException, ExecutionException {
        this.cache.invalidateRevision(input.gridScope(), input.graph().revision());
        progress.publish(TrinityPlanningProgress.withoutUnits(
                TrinityPlanningProgressPhase.REACHABLE_SUBGRAPH,
                TrinityPlanningProgressMeasure.INDETERMINATE));
        return this.cache.computeInline(
                input.gridScope(),
                TrinityComputationNamespace.REACHABLE_GRAPH,
                input.graph().revision(),
                new ReachableGraphKey(input.graph().reachabilityKey(input.target()), input.graph().patterns(), input.graph().reusableInputFallbacks()),
                () -> TrinityCachedComputation.cacheable(input.graph().reachableSubgraph(input.target())));
    }

    private TrinityPlanningComputationResult calculateMaterial(TrinityPlanningInput input,
                                                               TrinityPlanningProgressReporter progress,
                                                               TrinityPlanningSession session,
                                                               long startedNanos,
                                                               TrinityComputationValue<TrinityCraftingGraph> reachable)
                                                                                                                        throws InterruptedException, ExecutionException {
        TrinityPlanningLimits limits = input.limits();
        TrinityPlanningControl feasibilityControl = session.feasibilityControl();
        CacheTrace cacheTrace = new CacheTrace();
        int patternCount = reachable.value().patterns().size();
        progress.publish(patternCount == 0 ?
                TrinityPlanningProgress.withoutUnits(
                        TrinityPlanningProgressPhase.EXPANDING_PATTERNS,
                        TrinityPlanningProgressMeasure.NONE) :
                TrinityPlanningProgress.exact(TrinityPlanningProgressPhase.EXPANDING_PATTERNS, 0, patternCount));
        TrinitySameItemPolicy sameItemPolicy = reachable.value().sameItemPolicy(input.target());
        CompiledGraphKey compiledKey = new CompiledGraphKey(
                reachable.value().patternsProducing(input.target()).isEmpty() ? Optional.of(input.target()) : Optional.empty(),
                reachable.value().patterns(),
                sameItemPolicy);
        TrinityComputationValue<TrinityAlgorithmResult<TrinityCompiledGraph>> compiled = this.cache.computeInline(
                input.gridScope(),
                TrinityComputationNamespace.TARGET_STRUCTURE,
                TrinityComputationCache.SEMANTIC_REVISION,
                compiledKey,
                () -> cacheSuccessful(compileStructure(
                        input.gridScope(),
                        reachable.value(),
                        input.target(),
                        limits,
                        feasibilityControl,
                        cacheTrace,
                        progress)));
        cacheTrace.targetStructureHit = compiled.cacheHit();
        if (!compiled.value().successful()) {
            long planningNanos = elapsedSince(startedNanos);
            return new TrinityPlanningComputationResult(
                    TrinityAlgorithmResult.failure(compiled.value().diagnostic()),
                    structurePath(reachable.cacheHit(), cacheTrace),
                    planningNanos,
                    cacheTrace.statistics(false));
        }

        TrinityCompiledGraph structure = compiled.value().value().forTarget(input.target());
        if (compiled.cacheHit() && !structure.reachableCycle()) {
            cacheTrace.dagRouteProofHits = structure.routeFamilies().size();
            if (structure.routeFamilies().isEmpty()) {
                structure = attachRouteFamilies(input.gridScope(), structure, cacheTrace, progress);
            }
        }
        Optional<TrinityPlanningDiagnostic> limitFailure = structuralLimitFailure(structure, limits);
        if (limitFailure.isPresent()) {
            long planningNanos = elapsedSince(startedNanos);
            return new TrinityPlanningComputationResult(
                    TrinityAlgorithmResult.failure(limitFailure.orElseThrow()),
                    structurePath(reachable.cacheHit(), cacheTrace),
                    planningNanos,
                    cacheTrace.statistics(false));
        }
        var cycles = structure.reachableCycle() ? new TrinityCycleProofCache(this.cache, input.gridScope()) : null;
        TrinityCompiledGraphProofView requestStructure = cycles == null ?
                attachRouteHints(input.gridScope(), structure, cacheTrace, progress) :
                new TrinityCompiledGraphProofView(structure, FastUtilCollections.mapOf(), cycles);
        int inventoryKeyCount = requestStructure.structure().relevantInventoryKeys().size();
        progress.publish(inventoryKeyCount == 0 ?
                TrinityPlanningProgress.withoutUnits(
                        TrinityPlanningProgressPhase.PROJECTING_REQUEST,
                        TrinityPlanningProgressMeasure.NONE) :
                TrinityPlanningProgress.exact(TrinityPlanningProgressPhase.PROJECTING_REQUEST, 0, inventoryKeyCount));
        TrinityPlanningInventory projectedInventory = input.inventory()
                .normalized(requestStructure.structure().sameItemPolicy())
                .project(requestStructure.structure().relevantInventoryKeys());
        if (inventoryKeyCount > 0) {
            progress.publish(TrinityPlanningProgress.exact(
                    TrinityPlanningProgressPhase.PROJECTING_REQUEST,
                    inventoryKeyCount,
                    inventoryKeyCount));
        }
        InFlightRequestKey inFlightKey = new InFlightRequestKey(
                compiledKey,
                input.target(),
                input.requestedAmount(),
                input.quantityMode(),
                projectedInventory,
                limits.maxScheduleStates(),
                limits.planningBudgetMs());
        TrinityComputationValue<TrinityAlgorithmResult<TrinityCraftingPlan>> solved = this.cache.computeInlineObserved(
                input.gridScope(),
                TrinityComputationNamespace.REQUEST_IN_FLIGHT,
                input.graph().revision(),
                inFlightKey,
                cacheHit -> {
                    if (cacheHit) {
                        progress.publish(TrinityPlanningProgress.withoutUnits(
                                TrinityPlanningProgressPhase.WAITING_FOR_SHARED_RESULT,
                                TrinityPlanningProgressMeasure.INDETERMINATE));
                    }
                },
                () -> TrinityCachedComputation.transientValue(solveWithinBudget(
                        requestStructure,
                        input,
                        projectedInventory,
                        limits,
                        session)));
        if (cycles != null) {
            cacheTrace.cycleUnitProofHits = cycles.unitHits;
            cacheTrace.mipTemplateHits = cycles.templateHits;
            cacheTrace.cycleUnitBuilds = cycles.unitBuilds;
            cacheTrace.mipTemplateBuilds = cycles.templateBuilds;
            cacheTrace.cycleUnitBuildNanos = cycles.unitNanos;
            cacheTrace.mipTemplateBuildNanos = cycles.templateNanos;
        } else if (solved.value().successful() && !solved.cacheHit()) {
            publishRouteHints(input.gridScope(), requestStructure.structure(), solved.value().value());
        }
        PlanningCachePath path = solved.cacheHit() ? PlanningCachePath.IN_FLIGHT_SHARED :
                structurePath(reachable.cacheHit(), cacheTrace);
        long planningNanos = requestPlanningNanos(solved.value(), solved.cacheHit(), startedNanos, session);
        return new TrinityPlanningComputationResult(
                withRequestTiming(solved.value(), solved.cacheHit(), planningNanos, session),
                path,
                planningNanos,
                cacheTrace.statistics(solved.cacheHit()));
    }

    private TrinityComputationValue<TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>>> expand(
                                                                                                      long gridScope, TrinityCraftingGraphPattern pattern, TrinityPlanningLimits limits, TrinityPlanningControl control)
                                                                                                                                                                                                                         throws InterruptedException, ExecutionException {
        return this.cache.computeInline(gridScope, TrinityComputationNamespace.PATTERN_EXPANSION,
                TrinityComputationCache.SEMANTIC_REVISION, pattern,
                () -> cacheSuccessful(this.pipeline.expandPattern(pattern, limits.maxBindingVariants(), control)));
    }

    private Optional<TrinityCompiledGraph> extendUpstream(long gridScope, TrinityCraftingGraph graph, AEKey target,
                                                          TrinityPlanningLimits limits, TrinityPlanningControl control, CacheTrace trace, TrinityPlanningProgressReporter progress)
                                                                                                                                                                                    throws InterruptedException, ExecutionException {
        if (graph.hasMatchingRules() || graph.patterns().size() < 2) return Optional.empty();
        var upstream = new ObjectArrayList<>(graph.patterns());
        var suffix = new ObjectArrayList<TrinityCraftingGraphPattern>();
        var output = target;
        Optional<TrinityAlgorithmResult<TrinityCompiledGraph>> cached = Optional.empty();
        while (upstream.size() > 1 && suffix.size() < MAX_UPSTREAM_PROBES) {
            if (control.cancellationRequested() || control.deadlineExceeded()) return Optional.empty();
            var roots = graph.patternsProducing(output);
            if (roots.size() != 1) break;
            var root = roots.getFirst();
            if (root.outputs().size() != 1 || !root.outputs().getFirst().what().equals(output)) break;
            // Follow one produced input. Other inputs can be new leaves. A merge or feedback
            // boundary stays in the independently compiled parent.
            AEKey parent = null;
            boolean simple = root.reusableBindings().isEmpty() && root.lifetimeTools().isEmpty();
            for (var slot : root.inputs()) {
                var alternatives = slot.alternatives();
                if (alternatives.size() != 1 || alternatives.getFirst().remainingKey() != null) {
                    simple = false;
                    break;
                }
                var input = alternatives.getFirst().stack().what();
                if (graph.patternsProducing(input).isEmpty()) continue;
                if (input.equals(output) || parent != null && !parent.equals(input)) {
                    simple = false;
                    break;
                }
                parent = input;
            }
            // Multi-input joins may still extend an already cached union of their parents.
            if ((!simple || parent == null) && !suffix.isEmpty()) break;
            if (!upstream.remove(root)) return Optional.empty();
            suffix.add(root);
            // This lookup never retains the temporary list. Freeze the key before publication.
            cached = this.cache.getIfPresent(gridScope, TrinityComputationNamespace.TARGET_STRUCTURE,
                    TrinityComputationCache.SEMANTIC_REVISION,
                    new CompiledGraphKey(Optional.empty(), upstream, TrinitySameItemPolicy.empty()));
            if (cached.isPresent()) break;
            if (!simple || parent == null) return Optional.empty();
            output = parent;
        }
        if (suffix.isEmpty()) return Optional.empty();
        TrinityCompiledGraph base;
        boolean reused = cached.isPresent();
        if (reused) {
            base = cached.orElseThrow().value();
        } else {
            var parent = new TrinityCraftingGraph(graph.revision(), upstream);
            for (var pattern : suffix) {
                if (parent.keys().contains(pattern.outputs().getFirst().what())) return Optional.empty();
            }
            var key = new CompiledGraphKey(Optional.empty(), parent.patterns(), TrinitySameItemPolicy.empty());
            AEKey parentTarget = output;
            var built = this.cache.computeInline(gridScope, TrinityComputationNamespace.TARGET_STRUCTURE,
                    TrinityComputationCache.SEMANTIC_REVISION, key, () -> cacheSuccessful(compileWhole(
                            gridScope, parent, parentTarget, limits, control, trace, progress)));
            if (!built.value().successful()) return Optional.empty();
            base = built.value().value();
            reused = built.cacheHit();
        }
        if (base.expandedVariantCount() > limits.maxBindingVariants() - suffix.size()) return Optional.empty();
        var timing = control.breakdown();
        long started = timing.start();
        var additions = new ObjectArrayList<TrinityPatternVariant>(suffix.size());
        int hits = 0;
        for (int i = suffix.size() - 1; i >= 0; i--) {
            if (control.cancellationRequested() || control.deadlineExceeded()) return Optional.empty();
            var expansion = expand(gridScope, suffix.get(i), limits, control);
            if (!expansion.value().successful() || expansion.value().value().size() != 1) return Optional.empty();
            if (expansion.cacheHit()) hits++;
            additions.add(expansion.value().value().getFirst());
        }
        var extended = TrinityTerminalExtension.extend(base, graph, target, additions);
        if (extended == null) return Optional.empty();
        timing.record(TrinitySubstage.EXTENSION, started);
        trace.patternExpansionHits += hits;
        trace.patternExpansionMisses += suffix.size() - hits;
        if (reused) trace.sharedPatterns = upstream.size();
        return Optional.of(extended);
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileStructure(
                                                                          long gridScope,
                                                                          TrinityCraftingGraph reachable,
                                                                          AEKey target,
                                                                          TrinityPlanningLimits limits,
                                                                          TrinityPlanningControl control,
                                                                          CacheTrace cacheTrace,
                                                                          TrinityPlanningProgressReporter progress)
                                                                                                                    throws InterruptedException, ExecutionException {
        var extended = extendUpstream(gridScope, reachable, target, limits, control, cacheTrace, progress);
        if (cacheTrace.sharedPatterns > 0) {
            publishExactProgress(progress, TrinityPlanningProgressPhase.EXPANDING_PATTERNS, reachable.patterns().size(), reachable.patterns().size());
        }
        var compiled = extended.isPresent() ? TrinityAlgorithmResult.success(extended.orElseThrow()) :
                compileWhole(gridScope, reachable, target, limits, control, cacheTrace, progress);
        if (!compiled.successful() || compiled.value().reachableCycle()) return compiled;
        return TrinityAlgorithmResult.success(attachRouteFamilies(gridScope, compiled.value(), cacheTrace, progress));
    }

    private TrinityAlgorithmResult<TrinityCompiledGraph> compileWhole(long gridScope, TrinityCraftingGraph reachable, AEKey target,
                                                                      TrinityPlanningLimits limits, TrinityPlanningControl control, CacheTrace cacheTrace,
                                                                      TrinityPlanningProgressReporter progress) throws InterruptedException, ExecutionException {
        var expanded = new ObjectArrayList<TrinityPatternVariant>(reachable.patterns().size());
        int totalVariants = 0;
        int completedPatterns = 0;
        for (TrinityCraftingGraphPattern pattern : reachable.patterns()) {
            var patternExpansion = expand(gridScope, pattern, limits, control);
            cacheTrace.recordPatternExpansion(patternExpansion.cacheHit());
            if (!patternExpansion.value().successful()) {
                return TrinityAlgorithmResult.failure(patternExpansion.value().diagnostic());
            }
            int patternVariants = patternExpansion.value().value().size();
            if (patternVariants > limits.maxBindingVariants() - totalVariants) {
                return TrinityAlgorithmResult.failure(variantLimit(
                        pattern.identity(),
                        limits.maxBindingVariants(),
                        (long) totalVariants + patternVariants));
            }
            totalVariants = Math.addExact(totalVariants, patternVariants);
            expanded.addAll(patternExpansion.value().value());
            completedPatterns = Math.incrementExact(completedPatterns);
            publishExactProgress(
                    progress,
                    TrinityPlanningProgressPhase.EXPANDING_PATTERNS,
                    completedPatterns,
                    reachable.patterns().size());
        }
        progress.publish(TrinityPlanningProgress.withoutUnits(
                TrinityPlanningProgressPhase.COMPACTING_VARIANTS,
                TrinityPlanningProgressMeasure.INDETERMINATE));
        TrinityAlgorithmResult<TrinityCompiledGraph> compiled = this.pipeline.compileExpanded(
                reachable,
                target,
                expanded,
                limits.maxSccKeys(),
                control);
        if (!compiled.successful()) {
            return compiled;
        }
        progress.publish(TrinityPlanningProgress.exact(
                TrinityPlanningProgressPhase.ANALYZING_TOPOLOGY,
                1,
                1));
        return compiled;
    }

    private TrinityCompiledGraph attachRouteFamilies(
                                                     long gridScope,
                                                     TrinityCompiledGraph compiled,
                                                     CacheTrace cacheTrace,
                                                     TrinityPlanningProgressReporter progress)
                                                                                               throws InterruptedException, ExecutionException {
        var topology = compiled.topology();
        int proofCount = 0;
        // Topology construction verifies that every output key belongs to a component.
        for (AEKey output : topology.variantsByOutputKey().keySet()) {
            if (!topology.components().get(topology.componentByKey().getInt(output)).cyclic()) proofCount++;
        }
        progress.publish(proofCount == 0 ?
                TrinityPlanningProgress.withoutUnits(
                        TrinityPlanningProgressPhase.BUILDING_STRUCTURAL_PROOFS,
                        TrinityPlanningProgressMeasure.NONE) :
                TrinityPlanningProgress.exact(TrinityPlanningProgressPhase.BUILDING_STRUCTURAL_PROOFS, 0, proofCount));
        int completedProofs = 0;
        var routeFamilies = new Object2ObjectLinkedOpenHashMap<AEKey, TrinityAcyclicRouteFamily>(proofCount);
        for (var indexed : topology.variantsByOutputKey().object2ObjectEntrySet()) {
            AEKey output = indexed.getKey();
            int componentIndex = topology.componentByKey().getInt(output);
            if (topology.components().get(componentIndex).cyclic()) continue;
            var candidates = indexed.getValue();
            if (candidates.size() == 1) {
                // The topology itself proves uniqueness. Keep the result in the compiled graph without a second cache
                // entry.
                routeFamilies.put(output, TrinityAcyclicRouteFamily.fromTopology(output, candidates));
            } else {
                var family = this.cache.computeInline(
                        gridScope,
                        TrinityComputationNamespace.DAG_ROUTE_PROOF,
                        TrinityComputationCache.SEMANTIC_REVISION,
                        new RouteKey(output, candidates),
                        () -> TrinityCachedComputation.cacheable(TrinityAcyclicRouteFamily.fromTopology(output, candidates)));
                cacheTrace.recordDagRouteProof(family.cacheHit());
                routeFamilies.put(output, family.value());
            }
            completedProofs = Math.incrementExact(completedProofs);
            publishExactProgress(
                    progress,
                    TrinityPlanningProgressPhase.BUILDING_STRUCTURAL_PROOFS,
                    completedProofs,
                    proofCount);
        }

        return compiled.withRouteFamilies(FastUtilCollections.immutableMap(routeFamilies));
    }

    private TrinityCompiledGraphProofView attachRouteHints(
                                                           long gridScope,
                                                           TrinityCompiledGraph compiled,
                                                           CacheTrace cacheTrace,
                                                           TrinityPlanningProgressReporter progress) {
        Object2ObjectLinkedOpenHashMap<AEKey, TrinityAcyclicRouteHint> hints = new Object2ObjectLinkedOpenHashMap<>();
        int totalHints = Math.toIntExact(compiled.routeFamilies().values().stream()
                .filter(family -> family.provedUniqueProducer().isEmpty())
                .count());
        progress.publish(totalHints == 0 ?
                TrinityPlanningProgress.withoutUnits(
                        TrinityPlanningProgressPhase.LOADING_ROUTE_HINTS,
                        TrinityPlanningProgressMeasure.NONE) :
                TrinityPlanningProgress.exact(TrinityPlanningProgressPhase.LOADING_ROUTE_HINTS, 0, totalHints));
        int completedHints = 0;
        for (TrinityAcyclicRouteFamily family : compiled.routeFamilies().values()) {
            if (family.provedUniqueProducer().isPresent()) {
                continue;
            }
            Optional<TrinityAcyclicRouteHint> cached = this.cache.getIfPresent(
                    gridScope,
                    TrinityComputationNamespace.DAG_ROUTE_HINT,
                    TrinityComputationCache.SEMANTIC_REVISION,
                    new RouteKey(family.output(), family.candidates()));
            if (cached.isPresent()) {
                cacheTrace.routeHintHits++;
                hints.put(family.output(), cached.orElseThrow());
            }
            completedHints = Math.incrementExact(completedHints);
            publishExactProgress(
                    progress,
                    TrinityPlanningProgressPhase.LOADING_ROUTE_HINTS,
                    completedHints,
                    totalHints);
        }
        return new TrinityCompiledGraphProofView(compiled, FastUtilCollections.immutableMap(hints), null);
    }

    private void publishRouteHints(
                                   long gridScope,
                                   TrinityCompiledGraph compiled,
                                   TrinityCraftingPlan plan) {
        for (TrinityAcyclicRouteFamily family : compiled.routeFamilies().values()) {
            if (family.provedUniqueProducer().isPresent()) {
                continue;
            }
            ObjectArrayList<TrinityPatternIdentity> selected = new ObjectArrayList<>();
            family.candidates().stream()
                    .map(TrinityPatternVariant::patternIdentity)
                    .distinct()
                    .filter(plan.patternFirings()::containsKey)
                    .forEach(selected::add);
            if (selected.isEmpty()) {
                continue;
            }
            TrinityAcyclicRouteHint hint = new TrinityAcyclicRouteHint(
                    family.output(),
                    FastUtilCollections.immutableList(selected));
            this.cache.publishIfAbsent(
                    gridScope,
                    TrinityComputationNamespace.DAG_ROUTE_HINT,
                    TrinityComputationCache.SEMANTIC_REVISION,
                    new RouteKey(family.output(), family.candidates()),
                    hint);
        }
    }

    private static Optional<TrinityPlanningDiagnostic> structuralLimitFailure(
                                                                              TrinityCompiledGraph structure,
                                                                              TrinityPlanningLimits limits) {
        if (structure.expandedVariantCount() > limits.maxBindingVariants()) {
            return Optional.of(variantLimit(
                    structure.patternIdentities().getLast(),
                    limits.maxBindingVariants(),
                    structure.expandedVariantCount()));
        }
        return structure.topology().components().stream()
                .filter(component -> component.keys().size() > limits.maxSccKeys())
                .findFirst()
                .map(component -> new TrinityPlanningDiagnostic(
                        TrinityPlanningDiagnosticCode.SCC_KEY_LIMIT,
                        Component.translatable("gui.data_energistics.trinity_planning.diagnostic.scc_key_limit"),
                        FastUtilCollections.mapOf(
                                TrinityDiagnosticField.LIMIT, limits.maxSccKeys(),
                                TrinityDiagnosticField.REQUIRED, component.keys().size())));
    }

    private static TrinityPlanningDiagnostic variantLimit(
                                                          TrinityPatternIdentity pattern,
                                                          int limit,
                                                          long required) {
        return new TrinityPlanningDiagnostic(
                TrinityPlanningDiagnosticCode.VARIANT_LIMIT,
                Component.translatable("gui.data_energistics.trinity_planning.diagnostic.variant_limit"),
                FastUtilCollections.mapOf(
                        TrinityDiagnosticField.LIMIT, limit,
                        TrinityDiagnosticField.REQUIRED, required,
                        TrinityDiagnosticField.PATTERN, pattern));
    }

    private static PlanningCachePath structurePath(boolean reachableHit, CacheTrace trace) {
        if (trace.routeHintHits > 0) {
            return PlanningCachePath.ROUTE_HINT_HIT;
        }
        if (trace.dagRouteProofHits > 0 && trace.cycleUnitProofHits > 0) {
            return PlanningCachePath.MIXED_PROOF_HIT;
        }
        if (trace.cycleUnitProofHits > 0) {
            return PlanningCachePath.CYCLE_UNIT_HIT;
        }
        if (trace.dagRouteProofHits > 0) {
            return PlanningCachePath.ROUTE_PROOF_HIT;
        }
        return reachableHit || trace.anyHit() ? PlanningCachePath.STRUCTURE_HIT : PlanningCachePath.MISS;
    }

    private TrinityAlgorithmResult<TrinityCraftingPlan> solveWithinBudget(
                                                                          TrinityCompiledGraphProofView structure,
                                                                          TrinityPlanningInput input,
                                                                          TrinityPlanningInventory projectedInventory,
                                                                          TrinityPlanningLimits limits,
                                                                          TrinityPlanningSession session) {
        // Compilation and every material/tool pass already share this deadline. Expiry never starts
        // a cancellation-only retry, and an incomplete solve is not evidence that a different route failed.
        session.beginSolving(TrinityPlanningProgressPhase.SOLVING_BOUNDED, limits.maxScheduleStates());
        return solveFirstFeasible(
                structure,
                input,
                projectedInventory,
                limits,
                session.feasibilityControl());
    }

    private static void publishExactProgress(TrinityPlanningProgressReporter progress,
                                             TrinityPlanningProgressPhase phase,
                                             int completed,
                                             int total) {
        if ((completed & 31) == 0 || completed == total) {
            progress.publish(TrinityPlanningProgress.exact(phase, completed, total));
        }
    }

    private TrinityAlgorithmResult<TrinityCraftingPlan> solveFirstFeasible(
                                                                           TrinityCompiledGraphProofView structure,
                                                                           TrinityPlanningInput input,
                                                                           TrinityPlanningInventory projectedInventory,
                                                                           TrinityPlanningLimits limits,
                                                                           TrinityPlanningControl control) {
        return this.pipeline.solve(
                structure,
                input.graph().revision(),
                input.requestedAmount(),
                input.quantityMode(),
                projectedInventory,
                limits,
                TrinityPlanningMode.FIRST_FEASIBLE,
                control);
    }

    private TrinityAlgorithmResult<TrinityCraftingPlan> withRequestTiming(
                                                                          TrinityAlgorithmResult<TrinityCraftingPlan> result,
                                                                          boolean sharedInFlight,
                                                                          long planningNanos,
                                                                          TrinityPlanningSession session) {
        if (!result.successful()) {
            return result;
        }
        TrinityCraftingPlan selectedPlan = result.value();
        TrinityPlanningStatistics statistics = selectedPlan.statistics();
        long mipNanos = sharedInFlight ? 0L : session.mipNanos();
        int solverPasses = sharedInFlight ? 0 : session.solverPasses();
        int solverModels = sharedInFlight ? 0 : session.solverModels();
        int jointStates = sharedInFlight ? 0 : session.jointStates();
        int routeStates = sharedInFlight ? 0 : session.routeStates();
        TrinityPlanningStatistics requestStatistics = statistics.withRequestMetrics(
                planningNanos,
                planningNanos,
                mipNanos,
                solverPasses,
                solverModels,
                jointStates,
                routeStates);
        return TrinityAlgorithmResult.success(selectedPlan.withPlanningStatistics(requestStatistics));
    }

    private long requestPlanningNanos(
                                      TrinityAlgorithmResult<TrinityCraftingPlan> result,
                                      boolean sharedInFlight,
                                      long startedNanos,
                                      TrinityPlanningSession session) {
        long elapsedNanos = elapsedSince(startedNanos);
        if (!result.successful() || sharedInFlight) {
            return elapsedNanos;
        }
        return Math.max(elapsedNanos, session.mipNanos());
    }

    private long elapsedSince(long startedNanos) {
        return Math.max(0L, this.nanoClock.getAsLong() - startedNanos);
    }

    private static <V> TrinityCachedComputation<TrinityAlgorithmResult<V>> cacheSuccessful(
                                                                                           TrinityAlgorithmResult<V> result) {
        return result.successful() ?
                TrinityCachedComputation.cacheable(result) :
                TrinityCachedComputation.transientValue(result);
    }

    private record ReachableGraphKey(AEKey target, ObjectList<TrinityCraftingGraphPattern> patterns,
                                     Object2ObjectMap<TrinityPatternIdentity, TrinityPlanningDiagnostic> reusableInputFallbacks) {}

    // Identical reachable publications and matching rules imply identical expanded transitions and topology.
    // Missing outputs keep separate failure diagnostics. In-flight plans always include the exact target.
    private record CompiledGraphKey(
                                    Optional<AEKey> unresolvedTarget,
                                    ObjectList<TrinityCraftingGraphPattern> patterns,
                                    TrinitySameItemPolicy sameItemPolicy) {}

    private record RouteKey(AEKey output, ObjectList<TrinityPatternVariant> candidates) {}

    private record InFlightRequestKey(
                                      CompiledGraphKey compiledGraph,
                                      AEKey target,
                                      BigInteger requestedAmount,
                                      CraftingQuantityMode quantityMode,
                                      TrinityPlanningInventory relevantInventory,
                                      int maxScheduleStates,
                                      int planningBudgetMs) {}

    private static final class CacheTrace {

        private int sharedPatterns;
        private int patternExpansionHits;
        private int patternExpansionMisses;
        private int dagRouteProofHits;
        private int cycleUnitProofHits;
        private int mipTemplateHits;
        private int cycleUnitBuilds;
        private int mipTemplateBuilds;
        private long cycleUnitBuildNanos;
        private long mipTemplateBuildNanos;
        private int routeHintHits;
        private boolean targetStructureHit;

        private void recordPatternExpansion(boolean hit) {
            if (hit) {
                this.patternExpansionHits++;
            } else {
                this.patternExpansionMisses++;
            }
        }

        private boolean anyHit() {
            return this.targetStructureHit || this.sharedPatterns > 0 || this.patternExpansionHits > 0 || this.dagRouteProofHits > 0 ||
                    this.cycleUnitProofHits > 0 || this.mipTemplateHits > 0 || this.routeHintHits > 0;
        }

        private void recordDagRouteProof(boolean hit) {
            if (hit) {
                this.dagRouteProofHits++;
            }
        }

        private TrinityPlanningCacheStatistics statistics(boolean inFlightShared) {
            return new TrinityPlanningCacheStatistics(
                    this.sharedPatterns,
                    this.patternExpansionHits,
                    this.patternExpansionMisses,
                    this.targetStructureHit,
                    this.dagRouteProofHits,
                    this.routeHintHits,
                    this.cycleUnitProofHits,
                    this.mipTemplateHits,
                    this.cycleUnitBuilds,
                    this.mipTemplateBuilds,
                    this.cycleUnitBuildNanos,
                    this.mipTemplateBuildNanos,
                    inFlightShared);
        }
    }
}
