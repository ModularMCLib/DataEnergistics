package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic.InputRequirement;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.TrinityCycleDemand;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.mip.template.TrinityMipCoefficientTemplate;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleUnitProof;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.selection.TrinityCyclePlanSelector;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.selection.TrinityCycleSelection;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.availability.TrinityUnavailableProducers;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration.demand.cache.TrinityCycleSelectionCache;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.schedule.TrinityVariantFiring;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityStronglyConnectedComponent;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityCycleDiagnosticEvidence;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityCycleDiagnosticOutcome;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticMaterialAccumulator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;
import com.fish_dan_.data_energistics.utils.AmountMath;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.Comparator;
import java.util.Optional;

/**
 * Aggregates reverse demands across a condensation graph and selects bounded routes without constructing plan stages.
 * <p>
 * Branching reverse-demand implementation with explicit DFS frames, journaled rollback and one shared route-state
 * budget.
 */
public final class TrinityGraphDemandAggregator {

    /**
     * Creates the state-isolated demand search using the shared cycle selector.
     */
    public static TrinityGraphDemandAggregator create(TrinityCyclePlanSelector cyclePlanSelector) {
        return new TrinityGraphDemandAggregator(cyclePlanSelector);
    }

    private static final String INTERNAL_ERROR_KEY = "gui.data_energistics.trinity_planning.diagnostic.internal_error";
    private static final String INSUFFICIENT_INPUT_KEY = "gui.data_energistics.trinity_planning.diagnostic.insufficient_input";
    private static final String SEARCH_LIMIT_KEY = "gui.data_energistics.trinity_planning.diagnostic.search_limit";
    private static final String CANCELLED_KEY = "gui.data_energistics.trinity_planning.diagnostic.cancelled";
    private static final String TIMEOUT_KEY = "gui.data_energistics.trinity_planning.diagnostic.timeout";

    private final TrinityCyclePlanSelector cyclePlanSelector;

    TrinityGraphDemandAggregator(TrinityCyclePlanSelector cyclePlanSelector) {
        this.cyclePlanSelector = cyclePlanSelector;
    }

    /**
     * Resolves all target, boundary, cycle-seed, and upstream demands into immutable firing selections.
     */
    public TrinityAlgorithmResult<TrinityGraphDemandSolution> aggregate(
                                                                        TrinityCraftingTopology topology,
                                                                        AEKey target,
                                                                        BigInteger requestedAmount,
                                                                        CraftingQuantityMode quantityMode,
                                                                        TrinityPlanningInventory inventory,
                                                                        TrinityPlanningLimits limits,
                                                                        TrinityPlanningMode mode,
                                                                        TrinityPlanningControl control) {
        if (requestedAmount.signum() <= 0) {
            throw new IllegalArgumentException("A Trinity graph demand request is incomplete");
        }
        return new PlanningAccumulator(
                topology,
                target,
                requestedAmount,
                quantityMode,
                inventory,
                limits,
                mode,
                control,
                FastUtilCollections.mapOf(),
                Int2ObjectMaps.emptyMap()).solve();
    }

    /** Resolves demand with quantity-independent cycle and coefficient proofs attached to the compiled structure. */
    public TrinityAlgorithmResult<TrinityGraphDemandSolution> aggregate(
                                                                        TrinityCraftingTopology topology,
                                                                        AEKey target,
                                                                        BigInteger requestedAmount,
                                                                        CraftingQuantityMode quantityMode,
                                                                        TrinityPlanningInventory inventory,
                                                                        TrinityPlanningLimits limits,
                                                                        TrinityPlanningMode mode,
                                                                        TrinityPlanningControl control,
                                                                        Object2ObjectMap<AEKey, TrinityCycleUnitProof> cycleUnitProofs,
                                                                        Int2ObjectMap<TrinityMipCoefficientTemplate> cycleMipTemplates) {
        return new PlanningAccumulator(
                topology,
                target,
                requestedAmount,
                quantityMode,
                inventory,
                limits,
                mode,
                control,
                cycleUnitProofs,
                cycleMipTemplates).solve();
    }

    /**
     * Owns the single thread-confined demand state traversed by explicit cursors and reversible producer choices.
     */
    private final class PlanningAccumulator {

        private final TrinityCraftingTopology topology;
        private final AEKey target;
        private final BigInteger requestedAmount;
        private final CraftingQuantityMode quantityMode;
        private final Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> inventory;
        private final ObjectSet<AEKey> unlimitedInventory;
        private final TrinityPlanningLimits limits;
        private final TrinityPlanningMode mode;
        private final TrinityPlanningControl control;
        private final Object2ObjectMap<AEKey, TrinityCycleUnitProof> cycleUnitProofs;
        private final Int2ObjectMap<TrinityMipCoefficientTemplate> cycleMipTemplates;
        private final Int2IntMap topologicalPositions;
        private final RouteSearchBudget routeSearchBudget;
        private final ObjectSet<TrinityPatternVariant> unavailableProducers;
        private final Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> feasibleProducers = new Object2ObjectLinkedOpenHashMap<>();
        private final Int2ObjectMap<Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>>> feasibleBoundaryProducers = new Int2ObjectOpenHashMap<>();
        private final Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> demand = new Object2ObjectLinkedOpenHashMap<>();
        private final Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> initialInputs = new Object2ObjectLinkedOpenHashMap<>();
        private final Object2ObjectLinkedOpenHashMap<AEKey, InputRequirement> inputShortages = new Object2ObjectLinkedOpenHashMap<>();
        private final Object2ObjectLinkedOpenHashMap<TrinityPatternVariant, TrinityRankedPatternFiring> acyclicFirings = new Object2ObjectLinkedOpenHashMap<>();
        private final ObjectArrayList<TrinityCycleSelection> cycleSolutions = new ObjectArrayList<>();
        private final ObjectArrayList<TrinityCycleDiagnosticEvidence> diagnosticCycles = new ObjectArrayList<>();
        private final ObjectArrayList<TrinityPlanningDiagnostic.PartialPlan> diagnosticMaterials = new ObjectArrayList<>();
        private final Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> unresolvedDemands = new Object2ObjectLinkedOpenHashMap<>();
        private final IntSet unprovedCycleComponents = new IntLinkedOpenHashSet();
        private final Int2ObjectMap<TrinityCycleDiagnosticEvidence> retainedCycleEvidence = new Int2ObjectOpenHashMap<>();
        private final Int2ObjectMap<Object2ObjectLinkedOpenHashMap<AEKey, BigInteger>> cycleOutputDemands = new Int2ObjectLinkedOpenHashMap<>();
        private final MutationJournal mutationJournal = new MutationJournal();
        private final TrinityCycleSelectionCache cycleSelections = new TrinityCycleSelectionCache();
        private int scheduleStates;
        private long mipNanos;
        private boolean diagnosticMode;
        private int diagnosticStartedRouteStates;
        private @Nullable TrinityPlanningDiagnostic diagnosticRootFailure;
        private @Nullable TrinityPlanningDiagnosticCode diagnosticCycleProofStop;

        private PlanningAccumulator(
                                    TrinityCraftingTopology topology,
                                    AEKey target,
                                    BigInteger requestedAmount,
                                    CraftingQuantityMode quantityMode,
                                    TrinityPlanningInventory available,
                                    TrinityPlanningLimits limits,
                                    TrinityPlanningMode mode,
                                    TrinityPlanningControl control,
                                    Object2ObjectMap<AEKey, TrinityCycleUnitProof> cycleUnitProofs,
                                    Int2ObjectMap<TrinityMipCoefficientTemplate> cycleMipTemplates) {
            this.topology = topology;
            this.target = target;
            this.requestedAmount = requestedAmount;
            this.quantityMode = quantityMode;
            this.inventory = new Object2ObjectLinkedOpenHashMap<>(available.finiteAmounts());
            this.unlimitedInventory = available.unlimitedKeys();
            this.limits = limits;
            this.mode = mode;
            this.control = control;
            this.cycleUnitProofs = cycleUnitProofs;
            this.cycleMipTemplates = cycleMipTemplates;
            this.topologicalPositions = topologicalPositions(topology);
            this.routeSearchBudget = new RouteSearchBudget(limits.maxScheduleStates(), control);
            this.unavailableProducers = TrinityUnavailableProducers.find(topology, available, control);
            this.demand.put(target, requestedAmount);
        }

        private TrinityAlgorithmResult<TrinityGraphDemandSolution> solve() {
            TrinityAlgorithmResult<TrinityGraphDemandSolution> result = solvePass();
            if (result.successful() || this.diagnosticMode ||
                    !canTryAlternative(result.diagnostic()) ||
                    this.control.cancellationRequested()) {
                return result;
            }
            if (this.control.deadlineExceeded()) {
                Object2ObjectLinkedOpenHashMap<TrinityDiagnosticField, Object> metadata = new Object2ObjectLinkedOpenHashMap<>(result.diagnostic().metadata());
                metadata.put(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.GRAPH);
                metadata.put(TrinityDiagnosticField.PRIOR_CODE, result.diagnostic().code());
                return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                        TrinityPlanningDiagnosticCode.MIP_TIMEOUT,
                        Component.translatable(TIMEOUT_KEY),
                        metadata,
                        result.diagnostic().detail(), result.diagnostic().work()));
            }
            this.mutationJournal.rollback(0);
            this.diagnosticMode = true;
            this.diagnosticRootFailure = result.diagnostic();
            this.diagnosticStartedRouteStates = this.routeSearchBudget.used();
            result.diagnostic().cycleEvidence().forEach(evidence -> this.retainedCycleEvidence.putIfAbsent(
                    evidence.componentIndex(),
                    evidence));
            return solvePass();
        }

        private TrinityAlgorithmResult<TrinityGraphDemandSolution> solvePass() {
            ObjectArrayList<SearchFrame> frames = new ObjectArrayList<>();
            frames.push(new ComponentCursor(this.topology.topologicalOrder().size() - 1));
            TrinityPlanningDiagnostic pendingFailure = null;
            while (!frames.isEmpty()) {
                // Check before rollback or candidate selection, including while propagating a failure.
                if (this.control.cancellationRequested()) return cancelled();
                if (this.control.deadlineExceeded()) return failed(deadlineExceeded().diagnostic());
                // A diagnostic pass reports one route. Its completed report and secondary stops are terminal;
                // revisiting producer choices would retain evidence from the abandoned diagnostic route.
                if (pendingFailure != null && (this.diagnosticMode || !canTryAlternative(pendingFailure))) return failed(pendingFailure);
                SearchFrame frame = frames.pop();
                if (frame instanceof ProducerChoiceFrame choice) {
                    if (pendingFailure != null) {
                        this.mutationJournal.rollback(choice.checkpoint);
                        choice.recordFirstFailure(pendingFailure);
                        pendingFailure = null;
                    }
                    SearchAction action = advanceChoice(choice);
                    if (action instanceof ContinueAction(SearchCursor cursor)) {
                        frames.push(choice);
                        frames.push(cursor);
                    } else if (action instanceof FailureAction(TrinityPlanningDiagnostic diagnostic)) {
                        pendingFailure = diagnostic;
                    } else {
                        throw new IllegalStateException("A Trinity producer choice returned an invalid search action");
                    }
                    continue;
                }
                if (pendingFailure != null) {
                    throw new IllegalStateException("A Trinity search failure bypassed its producer choice");
                }

                SearchAction action = advanceCursor((SearchCursor) frame);
                switch (action) {
                    case ContinueAction(SearchCursor cursor) -> frames.push(cursor);
                    case ChoiceAction(ProducerChoiceFrame choice1) -> frames.push(choice1);
                    case CompleteAction(TrinityGraphDemandSolution solution) -> {
                        return TrinityAlgorithmResult.success(solution);
                    }
                    case FailureAction(TrinityPlanningDiagnostic diagnostic) -> pendingFailure = diagnostic;
                    default -> {}
                }
            }
            if (pendingFailure != null) {
                return TrinityAlgorithmResult.failure(pendingFailure);
            }
            return failed(TrinityPlanningDiagnosticCode.INTERNAL_ERROR, INTERNAL_ERROR_KEY, FastUtilCollections.mapOf());
        }

        private SearchAction advanceCursor(SearchCursor cursor) {
            return switch (cursor) {
                case ComponentCursor component -> advanceComponent(component);
                case AcyclicKeyCursor acyclic -> advanceAcyclic(acyclic);
                case CycleSupplyCursor supply -> advanceCycleSupply(supply);
                case CycleSolveCursor cycle -> advanceCycleSolve(cycle.component(), cycle.position());
                case CycleInputCursor cycleInput -> advanceCycleInput(cycleInput);
            };
        }

        private SearchAction advanceComponent(ComponentCursor cursor) {
            StopState state = stopState(this.control);
            if (state == StopState.CANCELLED) {
                return failureAction(cancelled());
            }
            if (state == StopState.DEADLINE_EXCEEDED) {
                return failureAction(failed(deadlineExceeded().diagnostic()));
            }
            if (cursor.position() < 0) {
                TrinityAlgorithmResult<TrinityGraphDemandSolution> completed = completeDemand();
                return completed.successful() ?
                        new CompleteAction(completed.value()) :
                        new FailureAction(completed.diagnostic());
            }
            int componentIndex = this.topology.topologicalOrder().getInt(cursor.position());
            TrinityStronglyConnectedComponent component = this.topology.components().get(componentIndex);
            if (!component.cyclic()) {
                return new ContinueAction(new AcyclicKeyCursor(component, 0, cursor.position()));
            }
            return new ContinueAction(new CycleSupplyCursor(component, 0, cursor.position()));
        }

        /** External producers are real alternatives even when their output belongs to a structural cycle. */
        private SearchAction advanceCycleSupply(CycleSupplyCursor cursor) {
            TrinityStronglyConnectedComponent component = cursor.component();
            if (cursor.keyIndex() >= component.keys().size()) {
                return new ContinueAction(new CycleSolveCursor(component, cursor.position()));
            }
            SearchCursor continuation = new CycleSupplyCursor(component, cursor.keyIndex() + 1, cursor.position());
            AEKey key = component.keys().get(cursor.keyIndex());
            BigInteger required = positiveDemand(key);
            if (required.signum() <= 0) {
                return new ContinueAction(continuation);
            }
            boolean requestedTarget = key.equals(this.target);
            BigInteger missing = required.subtract(availableUpTo(key, required));
            if (requestedTarget) {
                missing = this.quantityMode == CraftingQuantityMode.NET_NEW ? required : missing.max(BigInteger.ONE);
            } else if (missing.signum() <= 0) {
                return new ContinueAction(continuation);
            }
            ObjectList<TrinityPatternVariant> candidates = producersFor(key, component.index(), true);
            if (candidates.isEmpty()) return new ContinueAction(continuation);
            // Keep existing inventory available to the cycle solver and ask upstream to make only the deficit.
            ProducerChoiceFrame choice = new ProducerChoiceFrame(component, key, missing, false,
                    candidates, continuation, this.mutationJournal.checkpoint());
            choice.cycleFallback = continuation;
            return new ChoiceAction(choice);
        }

        private SearchAction advanceCycleSolve(TrinityStronglyConnectedComponent component, int position) {
            if (this.diagnosticMode) return advanceDiagnosticCycle(component, position);
            TrinityAlgorithmResult<Optional<PreparedCycle>> prepared = prepareCycleComponent(component);
            if (!prepared.successful()) {
                return failureAction(failed(prepared.diagnostic()));
            }
            if (prepared.value().isEmpty()) {
                return new ContinueAction(new ComponentCursor(position - 1));
            }
            PreparedCycle cycle = prepared.value().orElseThrow();
            return new ContinueAction(new CycleInputCursor(
                    component,
                    cycle,
                    FastUtilCollections.immutableList(cycle.solution().initialInputs().object2ObjectEntrySet()),
                    0,
                    position));
        }

        private TrinityAlgorithmResult<TrinityGraphDemandSolution> completeDemand() {
            boolean unresolvedCycleOutput = this.cycleOutputDemands.values().stream()
                    .flatMap(amounts -> amounts.values().stream())
                    .anyMatch(amount -> amount.signum() > 0);
            if (unresolvedCycleOutput && !this.diagnosticMode) {
                return failed(
                        TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                        INTERNAL_ERROR_KEY,
                        FastUtilCollections.mapOf());
            }
            if (unresolvedCycleOutput) {
                this.cycleOutputDemands.values().forEach(amounts -> amounts.forEach(
                        this::recordUnresolvedMaximum));
            }
            for (Object2ObjectMap.Entry<AEKey, BigInteger> remaining : this.demand.object2ObjectEntrySet()) {
                BigInteger required = remaining.getValue().max(BigInteger.ZERO);
                if (required.signum() > 0) {
                    if (this.diagnosticMode && !this.topology.variantsByOutputKey()
                            .getOrDefault(remaining.getKey(), ObjectList.of())
                            .isEmpty()) {
                        recordUnresolvedMaximum(remaining.getKey(), required);
                        putState(this.demand, remaining.getKey(), BigInteger.ZERO);
                        continue;
                    }
                    BigInteger reserved = reserveFromInventory(remaining.getKey(), required);
                    BigInteger missing = required.subtract(reserved);
                    if (missing.signum() > 0) {
                        recordShortage(remaining.getKey(), required, reserved, missing);
                    }
                    putState(this.demand, remaining.getKey(), BigInteger.ZERO);
                }
            }
            if (this.diagnosticMode) {
                return diagnosticFailure();
            }
            if (!this.inputShortages.isEmpty()) {
                return insufficient();
            }
            return TrinityAlgorithmResult.success(new TrinityGraphDemandSolution(
                    this.initialInputs,
                    this.acyclicFirings,
                    this.cycleSolutions,
                    Math.addExact(this.scheduleStates, this.routeSearchBudget.used()),
                    this.mipNanos));
        }

        private SearchAction advanceAcyclic(AcyclicKeyCursor cursor) {
            TrinityStronglyConnectedComponent component = cursor.component();
            if (cursor.keyIndex() >= component.keys().size()) {
                return new ContinueAction(new ComponentCursor(cursor.position() - 1));
            }
            SearchCursor continuation = new AcyclicKeyCursor(
                    component,
                    cursor.keyIndex() + 1,
                    cursor.position());
            AEKey key = component.keys().get(cursor.keyIndex());
            BigInteger required = positiveDemand(key);
            boolean forceFinalProduction = key.equals(this.target) &&
                    this.quantityMode == CraftingQuantityMode.FINAL_TOTAL;
            if (required.signum() <= 0 && !forceFinalProduction) {
                return new ContinueAction(continuation);
            }

            boolean netNewTarget = key.equals(this.target) &&
                    this.quantityMode == CraftingQuantityMode.NET_NEW;
            if (!netNewTarget && required.signum() > 0) {
                BigInteger reserved = reserveFromInventory(key, required);
                mergeState(this.demand, key, reserved.negate());
            }
            BigInteger missing = positiveDemand(key);
            if (missing.signum() <= 0 && !forceFinalProduction) {
                return new ContinueAction(continuation);
            }

            ObjectList<TrinityPatternVariant> candidates = producersFor(key, component.index(), false);
            if (candidates.isEmpty()) {
                if (missing.signum() > 0) {
                    BigInteger allocated = required.subtract(missing);
                    recordShortage(key, required, allocated, missing);
                    mergeState(this.demand, key, missing.negate());
                    if (!this.diagnosticMode) return failureAction(insufficient());
                    return new ContinueAction(continuation);
                }
                return failureAction(failed(
                        TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                        INSUFFICIENT_INPUT_KEY,
                        FastUtilCollections.mapOf(TrinityDiagnosticField.KEY, key, TrinityDiagnosticField.REQUIRED, required)));
            }
            BigInteger outputDemand = missing.signum() > 0 ? missing : BigInteger.ONE;
            if (this.diagnosticMode) {
                if (!applyDiagnosticProducer(component, key, candidates.getFirst(), outputDemand, false)) {
                    mergeState(this.demand, key, outputDemand.negate());
                }
                return new ContinueAction(continuation);
            }
            return new ChoiceAction(new ProducerChoiceFrame(
                    component,
                    key,
                    outputDemand,
                    false,
                    candidates,
                    continuation,
                    this.mutationJournal.checkpoint()));
        }

        private TrinityAlgorithmResult<Optional<PreparedCycle>> prepareCycleComponent(
                                                                                      TrinityStronglyConnectedComponent component) {
            Optional<CyclePreparation> prepared = prepareCycleRequest(component);
            if (prepared.isEmpty()) {
                return TrinityAlgorithmResult.success(Optional.empty());
            }
            CyclePreparation request = prepared.orElseThrow();
            TrinityAlgorithmResult<TrinityCycleSelection> solved = selectCycle(component, request);
            if (!solved.successful()) {
                return failedNested(solved.diagnostic());
            }
            TrinityCycleSelection selection = solved.value();
            if (request.demand().requiredNetChangeLowerBounds().entrySet().stream()
                    .anyMatch(entry -> selection.exportableNet()
                            .getOrDefault(entry.getKey(), BigInteger.ZERO)
                            .compareTo(entry.getValue()) < 0)) {
                return failed(
                        TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                        INTERNAL_ERROR_KEY,
                        FastUtilCollections.mapOf(TrinityDiagnosticField.COMPONENT, component.index()));
            }
            return TrinityAlgorithmResult.success(Optional.of(new PreparedCycle(
                    selection,
                    request.internalRequirements(),
                    request.producibleInputs())));
        }

        private Optional<CyclePreparation> prepareCycleRequest(TrinityStronglyConnectedComponent component) {
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> internalRequirements = new Object2ObjectLinkedOpenHashMap<>();
            Object2ObjectMap<AEKey, BigInteger> recordedCycleOutputs = this.cycleOutputDemands.get(component.index());
            Object2ObjectMap<AEKey, BigInteger> requestedCycleOutputs = recordedCycleOutputs == null ?
                    FastUtilCollections.mapOf() : recordedCycleOutputs;
            boolean requiresCycle = !requestedCycleOutputs.isEmpty();
            for (AEKey key : component.keys()) {
                BigInteger required = positiveDemand(key);
                if (required.signum() <= 0) {
                    continue;
                }
                internalRequirements.put(key, required);
            }
            for (Object2ObjectMap.Entry<AEKey, BigInteger> requirement : internalRequirements.object2ObjectEntrySet()) {
                AEKey key = requirement.getKey();
                if (key.equals(this.target) || availableUpTo(key, requirement.getValue()).compareTo(requirement.getValue()) < 0) {
                    requiresCycle = true;
                    break;
                }
            }
            if (!requiresCycle) {
                internalRequirements.forEach((key, required) -> {
                    BigInteger reserved = reserveFromInventory(key, required);
                    mergeState(this.demand, key, reserved.negate());
                });
                return Optional.empty();
            }

            ObjectOpenHashSet<AEKey> demandedCycleKeys = new ObjectOpenHashSet<>(internalRequirements.keySet());
            demandedCycleKeys.addAll(requestedCycleOutputs.keySet());
            ObjectSet<AEKey> producibleInputs = producibleInputs(component);
            TrinityCycleUnitProof unitProof = selectUnitProof(component, demandedCycleKeys, producibleInputs);
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> settledWithdrawals = new Object2ObjectLinkedOpenHashMap<>();
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> terminalBalances = new Object2ObjectLinkedOpenHashMap<>();
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> requiredNetChanges = new Object2ObjectLinkedOpenHashMap<>();
            for (Object2ObjectMap.Entry<AEKey, BigInteger> requirement : internalRequirements.object2ObjectEntrySet()) {
                AEKey key = requirement.getKey();
                BigInteger required = requirement.getValue();
                if (key.equals(this.target) && this.quantityMode == CraftingQuantityMode.NET_NEW) {
                    merge(requiredNetChanges, key, required);
                    continue;
                }
                if (key.equals(this.target)) {
                    terminalBalances.put(key, required);
                } else {
                    settledWithdrawals.put(key, required);
                }
                BigInteger shortage = required
                        .subtract(availableUpTo(key, required))
                        .max(BigInteger.ZERO);
                if (key.equals(this.target)) {
                    shortage = shortage.max(BigInteger.ONE);
                }
                if (shortage.signum() > 0) {
                    requiredNetChanges.put(key, shortage);
                }
            }
            requestedCycleOutputs.forEach((key, amount) -> {
                merge(settledWithdrawals, key, amount);
                merge(requiredNetChanges, key, amount);
            });
            TrinityCycleDemand cycleDemand = new TrinityCycleDemand(
                    settledWithdrawals,
                    terminalBalances,
                    requiredNetChanges,
                    this.quantityMode == CraftingQuantityMode.NET_NEW && component.keys().contains(this.target) ?
                            ObjectSet.of(this.target) : ObjectSet.of());
            return Optional.of(new CyclePreparation(
                    internalRequirements,
                    cycleDemand,
                    producibleInputs,
                    unitProof));
        }

        private @Nullable TrinityCycleUnitProof selectUnitProof(
                                                                TrinityStronglyConnectedComponent component,
                                                                ObjectSet<AEKey> demandedKeys,
                                                                ObjectSet<AEKey> producibleInputs) {
            for (AEKey key : component.keys()) {
                if (demandedKeys.contains(key)) {
                    TrinityCycleUnitProof proof = this.cycleUnitProofs.get(key);
                    if (proof != null) {
                        return proof.instantiate(this.inventory, component.keys(), producibleInputs);
                    }
                }
            }
            return null;
        }

        private TrinityAlgorithmResult<TrinityCycleSelection> selectCycle(
                                                                          TrinityStronglyConnectedComponent component,
                                                                          CyclePreparation request) {
            if (this.control.cancellationRequested()) return cancelled();
            if (this.control.deadlineExceeded()) return failed(deadlineExceeded().diagnostic());
            return this.cycleSelections.select(component.index(), request.demand(), this.inventory,
                    request.producibleInputs(), request.unitProof(), () -> calculateCycle(component, request));
        }

        private TrinityAlgorithmResult<TrinityCycleSelection> calculateCycle(
                                                                             TrinityStronglyConnectedComponent component,
                                                                             CyclePreparation request) {
            TrinityMipCoefficientTemplate template = this.cycleMipTemplates.get(component.index());
            if (template == null) {
                return TrinityGraphDemandAggregator.this.cyclePlanSelector.select(
                        component,
                        request.demand(),
                        this.inventory,
                        request.producibleInputs(),
                        this.limits.maxScheduleStates(),
                        this.mode,
                        this.control);
            }
            return TrinityGraphDemandAggregator.this.cyclePlanSelector.select(
                    component,
                    request.demand(),
                    this.inventory,
                    request.producibleInputs(),
                    this.limits.maxScheduleStates(),
                    this.mode,
                    this.control,
                    request.unitProof(),
                    template);
        }

        private SearchAction advanceDiagnosticCycle(
                                                    TrinityStronglyConnectedComponent component,
                                                    int position) {
            Optional<CyclePreparation> prepared = prepareCycleRequest(component);
            if (prepared.isEmpty()) {
                return new ContinueAction(new ComponentCursor(position - 1));
            }
            CyclePreparation request = prepared.orElseThrow();
            TrinityCycleDiagnosticEvidence evidence = this.retainedCycleEvidence.get(component.index());
            if (evidence != null && !satisfies(evidence, request.demand())) {
                evidence = null;
            }
            TrinityPlanningDiagnostic cycleFailure = null;
            if (evidence == null) {
                TrinityAlgorithmResult<TrinityCycleSelection> selected = selectCycle(component, request);
                if (selected.successful()) {
                    evidence = TrinityCycleDiagnosticEvidence.fromSelection(selected.value(), request.demand());
                } else {
                    cycleFailure = selected.diagnostic();
                    if (cycleFailure.code() == TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED ||
                            this.control.cancellationRequested()) {
                        return failureAction(cancelled());
                    }
                    if (!canTryAlternative(cycleFailure)) return failureAction(failedNested(cycleFailure));
                    evidence = cycleFailure.cycleEvidence().stream()
                            .filter(candidate -> candidate.componentIndex() == component.index())
                            .filter(candidate -> satisfies(candidate, request.demand()))
                            .findFirst()
                            .orElse(null);
                }
            }
            if (evidence == null) {
                Object2ObjectMap<AEKey, BigInteger> coveredMissing = FastUtilCollections.mapOf();
                Optional<TrinityPlanningDiagnostic.PartialPlan> partial = cycleFailure.partialPlan();
                if (partial.isPresent()) {
                    TrinityPlanningDiagnostic.PartialPlan retained = partial.orElseThrow();
                    coveredMissing = retained.missingItems();
                    retainDiagnosticMaterial(retained);
                }
                if (this.diagnosticCycleProofStop == null) {
                    this.diagnosticCycleProofStop = (TrinityPlanningDiagnosticCode) cycleFailure.metadata().getOrDefault(
                            TrinityDiagnosticField.DIAGNOSTIC_CYCLE_PROOF_STOP, cycleFailure.code());
                }
                Object2ObjectMap<AEKey, BigInteger> provedMissing = coveredMissing;
                request.internalRequirements().forEach((key, amount) -> recordResidualUnresolved(
                        key,
                        amount,
                        provedMissing));
                this.cycleOutputDemands
                        .getOrDefault(component.index(), new Object2ObjectLinkedOpenHashMap<>())
                        .forEach((key, amount) -> recordResidualUnresolved(key, amount, provedMissing));
                request.internalRequirements().keySet().forEach(key -> putState(this.demand, key, BigInteger.ZERO));
                if (this.cycleOutputDemands.containsKey(component.index())) {
                    putState(this.cycleOutputDemands, component.index(), new Object2ObjectLinkedOpenHashMap<>());
                }
                this.unprovedCycleComponents.add(component.index());
                return new ContinueAction(new ComponentCursor(position - 1));
            }

            var cycleEffect = evidence.netChange();
            var cycleInputs = evidence.initialInputs();
            TrinityCycleDiagnosticOutcome outcome = TrinityCycleDiagnosticOutcome.create(
                    evidence,
                    this.inventory,
                    request.producibleInputs(),
                    key -> returnedBoundaryInput(component, key, cycleInputs.get(key), cycleEffect));
            for (Object2ObjectMap.Entry<AEKey, BigInteger> actual : outcome.actualInputs().object2ObjectEntrySet()) {
                BigInteger reserved = reserveFromInventory(actual.getKey(), actual.getValue());
                if (!reserved.equals(actual.getValue())) {
                    return failureAction(failed(
                            TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                            INTERNAL_ERROR_KEY,
                            FastUtilCollections.mapOf(TrinityDiagnosticField.COMPONENT, component.index())));
                }
            }
            outcome.inputRequirements().forEach((key, requirement) -> recordShortage(
                    key,
                    requirement.required(),
                    requirement.available(),
                    requirement.missing()));
            outcome.boundaryInputs().forEach((key, amount) -> {
                if (returnedBoundaryInput(component, key, amount, cycleEffect)) {
                    applyReturnedBoundaryInput(key, amount, cycleEffect);
                } else if (this.unlimitedInventory.contains(key)) {
                    reserveFromInventory(key, amount);
                } else if (this.topology.componentByKey().getOrDefault(key, -1) == component.index()) {
                    // This component is being settled now. Route its seed through the upstream producer
                    // here so it is available before the cycle and does not remain pending in this component.
                    BigInteger missing = amount.subtract(reserveFromInventory(key, amount));
                    var producer = producersFor(key, component.index(), true).getFirst();
                    applyDiagnosticProducer(component, key, producer, missing, true);
                } else {
                    mergeState(this.demand, key, amount);
                }
            });
            this.diagnosticCycles.add(evidence);
            setScheduleStates(Math.addExact(this.scheduleStates, evidence.scheduleStates()));
            setMipNanos(Math.addExact(this.mipNanos, evidence.mipNanos()));
            request.internalRequirements().keySet().forEach(key -> putState(this.demand, key, BigInteger.ZERO));
            if (this.cycleOutputDemands.containsKey(component.index())) {
                putState(this.cycleOutputDemands, component.index(), new Object2ObjectLinkedOpenHashMap<>());
            }
            return new ContinueAction(new ComponentCursor(position - 1));
        }

        private SearchAction advanceCycleInput(CycleInputCursor cursor) {
            TrinityStronglyConnectedComponent component = cursor.component();
            PreparedCycle prepared = cursor.prepared();
            if (cursor.inputIndex() >= cursor.inputs().size()) {
                return finishCycleComponent(component, prepared, cursor.position());
            }
            SearchCursor continuation = new CycleInputCursor(
                    component,
                    prepared,
                    cursor.inputs(),
                    cursor.inputIndex() + 1,
                    cursor.position());
            Object2ObjectMap.Entry<AEKey, BigInteger> input = cursor.inputs().get(cursor.inputIndex());
            AEKey key = input.getKey();
            BigInteger required = input.getValue();
            var cycleEffect = prepared.solution().netChange();
            if (returnedBoundaryInput(component, key, required, cycleEffect)) {
                applyReturnedBoundaryInput(key, required, cycleEffect);
                return new ContinueAction(continuation);
            }
            if (this.unlimitedInventory.contains(key)) {
                reserveFromInventory(key, required);
                return new ContinueAction(continuation);
            }
            BigInteger available = this.inventory.getOrDefault(key, BigInteger.ZERO);
            if (available.compareTo(required) >= 0) {
                reserveFromInventory(key, required);
                return new ContinueAction(continuation);
            }
            if (!prepared.producibleInputs().contains(key)) {
                BigInteger reserved = reserveFromInventory(key, required);
                BigInteger missing = required.subtract(reserved);
                recordShortage(key, required, reserved, missing);
                if (!this.diagnosticMode) return failureAction(insufficient());
                return new ContinueAction(continuation);
            }
            int inputComponent = this.topology.componentByKey().getOrDefault(key, -1);
            int cyclePosition = this.topologicalPositions.get(component.index());
            int inputPosition = this.topologicalPositions.get(inputComponent);
            if (inputPosition < cyclePosition) {
                mergeState(this.demand, key, required);
                return new ContinueAction(continuation);
            }
            if (inputComponent != component.index()) {
                return failureAction(failed(
                        TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                        INTERNAL_ERROR_KEY,
                        FastUtilCollections.mapOf(TrinityDiagnosticField.KEY, key)));
            }
            BigInteger missing = required.subtract(reserveFromInventory(key, required));
            ObjectList<TrinityPatternVariant> candidates = producersFor(key, component.index(), true);
            if (candidates.isEmpty()) {
                recordShortage(key, required, required.subtract(missing), missing);
                return new ContinueAction(continuation);
            }
            return new ChoiceAction(new ProducerChoiceFrame(
                    component,
                    key,
                    missing,
                    true,
                    candidates,
                    continuation,
                    this.mutationJournal.checkpoint()));
        }

        private boolean returnedBoundaryInput(TrinityStronglyConnectedComponent component, AEKey key,
                                              BigInteger required, Object2ObjectMap<AEKey, BigInteger> cycleEffect) {
            return this.topologicalPositions.get(this.topology.componentByKey().getOrDefault(key, -1)) <
                    this.topologicalPositions.get(component.index()) &&
                    required.compareTo(cycleEffect.getOrDefault(key, BigInteger.ZERO).negate()) > 0;
        }

        private void applyReturnedBoundaryInput(AEKey key, BigInteger required, Object2ObjectMap<AEKey, BigInteger> cycleEffect) {
            BigInteger consumed = cycleEffect.getOrDefault(key, BigInteger.ZERO).negate().max(BigInteger.ZERO);
            putState(this.demand, key, positiveDemand(key).add(consumed).max(required));
        }

        private SearchAction finishCycleComponent(
                                                  TrinityStronglyConnectedComponent component,
                                                  PreparedCycle prepared,
                                                  int position) {
            TrinityCycleSelection solution = prepared.solution();
            addState(this.cycleSolutions, solution);
            setScheduleStates(Math.addExact(this.scheduleStates, solution.scheduleStates()));
            setMipNanos(Math.addExact(this.mipNanos, solution.mipNanos()));
            prepared.internalRequirements().keySet().forEach(key -> putState(this.demand, key, BigInteger.ZERO));
            if (this.cycleOutputDemands.containsKey(component.index())) {
                putState(this.cycleOutputDemands, component.index(), new Object2ObjectLinkedOpenHashMap<>());
            }
            return new ContinueAction(new ComponentCursor(position - 1));
        }

        private SearchAction advanceChoice(ProducerChoiceFrame choice) {
            while (choice.nextCandidateIndex < choice.candidates.size()) {
                if (this.control.cancellationRequested()) return failureAction(cancelled());
                if (this.control.deadlineExceeded()) return failureAction(failed(deadlineExceeded().diagnostic()));
                if (!this.routeSearchBudget.tryConsume()) {
                    return failureAction(routeSearchLimit());
                }
                TrinityPatternVariant selected = choice.candidates.get(choice.nextCandidateIndex++);
                TrinityAlgorithmResult<StepSuccess> applied = applyProducerChoice(
                        choice.outputComponent,
                        choice.key,
                        selected,
                        choice.outputDemand,
                        choice.crossBoundaryInput);
                if (applied.successful()) {
                    if (choice.cycleFallback != null && choice.key.equals(this.target) &&
                            this.quantityMode == CraftingQuantityMode.FINAL_TOTAL) {
                        BigInteger stored = reserveFromInventory(choice.key, positiveDemand(choice.key));
                        mergeState(this.demand, choice.key, stored.negate());
                    }
                    return new ContinueAction(choice.continuation);
                }
                TrinityPlanningDiagnostic diagnostic = applied.diagnostic();
                if (!canTryAlternative(diagnostic)) return failureAction(failed(diagnostic));
                this.mutationJournal.rollback(choice.checkpoint);
                choice.recordFirstFailure(diagnostic);
            }
            if (choice.cycleFallback != null) {
                SearchCursor fallback = choice.cycleFallback;
                choice.cycleFallback = null;
                this.mutationJournal.rollback(choice.checkpoint);
                return new ContinueAction(fallback);
            }
            if (choice.bestDiagnostic != null) {
                return failureAction(failed(choice.bestDiagnostic));
            }
            return failureAction(failed(
                    TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                    INTERNAL_ERROR_KEY,
                    FastUtilCollections.mapOf(TrinityDiagnosticField.KEY, choice.key)));
        }

        private TrinityAlgorithmResult<StepSuccess> applyProducerChoice(
                                                                        TrinityStronglyConnectedComponent outputComponent,
                                                                        AEKey key,
                                                                        TrinityPatternVariant selected,
                                                                        BigInteger outputDemand,
                                                                        boolean crossBoundaryInput) {
            int cyclicOwner = this.topology.cyclicOwnerByVariant().getOrDefault(selected, -1);
            if (cyclicOwner >= 0 && cyclicOwner != outputComponent.index()) {
                int ownerPosition = this.topologicalPositions.get(cyclicOwner);
                int outputPosition = this.topologicalPositions.get(outputComponent.index());
                if (ownerPosition >= outputPosition) {
                    return failed(
                            TrinityPlanningDiagnosticCode.INTERNAL_ERROR,
                            INTERNAL_ERROR_KEY,
                            FastUtilCollections.mapOf(TrinityDiagnosticField.KEY, key));
                }
                mergeCycleOutputDemand(cyclicOwner, key, outputDemand);
                if (!crossBoundaryInput) {
                    mergeState(this.demand, key, outputDemand.negate());
                }
                return TrinityAlgorithmResult.success(StepSuccess.INSTANCE);
            }
            BigInteger count = AmountMath.ceilDivideNonNegative(outputDemand, selected.dependencyOutputs().get(key));
            int rank = Math.multiplyExact(this.topologicalPositions.get(outputComponent.index()), 2);
            if (crossBoundaryInput || outputComponent.cyclic()) {
                rank = Math.subtractExact(rank, 1);
            }
            registerAcyclic(selected, count, rank);
            applyReverseDemand(selected, count, crossBoundaryInput ? key : null);
            if (!this.diagnosticMode) {
                // Inputs with no producer anywhere in the captured graph cannot receive later coproduct credit.
                // Their aggregate demand only grows, so exceeding remaining stock already disproves this branch.
                for (AEKey input : selected.inputs().keySet()) {
                    if (this.unlimitedInventory.contains(input) ||
                            !this.topology.variantsByOutputKey().getOrDefault(input, ObjectList.of()).isEmpty())
                        continue;
                    BigInteger required = positiveDemand(input);
                    if (availableUpTo(input, required).compareTo(required) >= 0) continue;
                    BigInteger reserved = reserveFromInventory(input, required);
                    recordShortage(input, required, reserved, required.subtract(reserved));
                    mergeState(this.demand, input, required.negate());
                    return insufficient();
                }
            }
            return TrinityAlgorithmResult.success(StepSuccess.INSTANCE);
        }

        private boolean applyDiagnosticProducer(TrinityStronglyConnectedComponent component, AEKey key,
                                                TrinityPatternVariant producer, BigInteger amount, boolean cycleInput) {
            if (this.routeSearchBudget.tryConsume() &&
                    applyProducerChoice(component, key, producer, amount, cycleInput).successful()) {
                return true;
            }
            recordUnresolvedMaximum(key, amount);
            return false;
        }

        private ObjectList<TrinityPatternVariant> producersFor(
                                                               AEKey key,
                                                               int outputComponent,
                                                               boolean crossBoundaryOnly) {
            // The topology already owns the ordered immutable list. Only filtered results need a request cache.
            if (!crossBoundaryOnly && (this.diagnosticMode || this.unavailableProducers.isEmpty())) {
                return this.topology.variantsByOutputKey().getOrDefault(key, ObjectList.of());
            }
            if (this.diagnosticMode) {
                return selectProducers(key, outputComponent, crossBoundaryOnly);
            }
            Object2ObjectMap<AEKey, ObjectList<TrinityPatternVariant>> cache = crossBoundaryOnly ?
                    this.feasibleBoundaryProducers.computeIfAbsent(outputComponent, ignored -> new Object2ObjectLinkedOpenHashMap<>()) :
                    this.feasibleProducers;
            return cache.computeIfAbsent(key, ignored -> selectProducers(key, outputComponent, crossBoundaryOnly));
        }

        private ObjectList<TrinityPatternVariant> selectProducers(
                                                                  AEKey key,
                                                                  int outputComponent,
                                                                  boolean crossBoundaryOnly) {
            int outputPosition = this.topologicalPositions.get(outputComponent);
            var candidates = this.topology.variantsByOutputKey().getOrDefault(key, ObjectList.of());
            var selected = new ObjectArrayList<TrinityPatternVariant>(candidates.size());
            for (var variant : candidates) {
                if (!this.diagnosticMode && this.unavailableProducers.contains(variant)) continue;
                if (!crossBoundaryOnly || inputsPrecede(variant, outputPosition)) selected.add(variant);
            }
            return selected;
        }

        private boolean inputsPrecede(TrinityPatternVariant variant, int position) {
            for (AEKey input : variant.inputs().keySet()) {
                int component = this.topology.componentByKey().getOrDefault(input, -1);
                if (this.topologicalPositions.get(component) >= position) return false;
            }
            return true;
        }

        private ObjectSet<AEKey> producibleInputs(TrinityStronglyConnectedComponent component) {
            int cyclePosition = this.topologicalPositions.get(component.index());
            ObjectLinkedOpenHashSet<AEKey> inputs = new ObjectLinkedOpenHashSet<>(component.keys());
            component.cycleVariants().forEach(variant -> inputs.addAll(variant.inputs().keySet()));
            ObjectLinkedOpenHashSet<AEKey> producible = new ObjectLinkedOpenHashSet<>();
            for (AEKey key : inputs) {
                for (var variant : this.topology.variantsByOutputKey().getOrDefault(key, ObjectList.of())) {
                    if (!this.diagnosticMode && this.unavailableProducers.contains(variant)) continue;
                    if (inputsPrecede(variant, cyclePosition)) {
                        producible.add(key);
                        break;
                    }
                }
            }
            inputs.stream().filter(this.unlimitedInventory::contains).forEach(producible::add);
            return FastUtilCollections.immutableSet(producible);
        }

        private void applyReverseDemand(
                                        TrinityPatternVariant variant,
                                        BigInteger count,
                                        @Nullable AEKey satisfiedBoundary) {
            variant.inputs().forEach((key, amount) -> mergeState(this.demand, key, amount.multiply(count)));
            variant.outputs().forEach((key, amount) -> {
                if (!key.equals(satisfiedBoundary)) {
                    mergeState(this.demand, key, amount.multiply(count).negate());
                }
            });
            variant.inputs().forEach((key, amount) -> {
                if (variant.outputs().containsKey(key)) {
                    BigInteger startup = variant.requiredInputAtStart(key, amount, count);
                    if (positiveDemand(key).compareTo(startup) < 0) {
                        putState(this.demand, key, startup);
                    }
                }
            });
        }

        private void registerAcyclic(TrinityPatternVariant variant, BigInteger count, int rank) {
            TrinityRankedPatternFiring added = new TrinityRankedPatternFiring(count, rank);
            TrinityRankedPatternFiring existing = this.acyclicFirings.get(variant);
            putState(
                    this.acyclicFirings,
                    variant,
                    existing == null ? added : new TrinityRankedPatternFiring(
                            existing.count().add(added.count()),
                            Math.min(existing.rank(), added.rank())));
        }

        private BigInteger reserveFromInventory(AEKey key, BigInteger required) {
            if (this.unlimitedInventory.contains(key)) {
                mergeState(this.initialInputs, key, required);
                return required;
            }
            BigInteger available = this.inventory.getOrDefault(key, BigInteger.ZERO);
            BigInteger reserved = required.min(available);
            if (reserved.signum() > 0) {
                BigInteger remaining = available.subtract(reserved);
                putState(this.inventory, key, remaining);
                mergeState(this.initialInputs, key, reserved);
            }
            return reserved;
        }

        private BigInteger availableUpTo(AEKey key, BigInteger usefulUpper) {
            return this.unlimitedInventory.contains(key) ?
                    usefulUpper : this.inventory.getOrDefault(key, BigInteger.ZERO).min(usefulUpper);
        }

        private BigInteger positiveDemand(AEKey key) {
            return this.demand.getOrDefault(key, BigInteger.ZERO).max(BigInteger.ZERO);
        }

        private <T> TrinityAlgorithmResult<T> insufficient() {
            Object2ObjectLinkedOpenHashMap<TrinityDiagnosticField, Object> metadata = new Object2ObjectLinkedOpenHashMap<>();
            metadata.put(TrinityDiagnosticField.SHORTAGE_KINDS, this.inputShortages.size());
            if (this.inputShortages.size() == 1) {
                Object2ObjectMap.Entry<AEKey, InputRequirement> shortage = this.inputShortages.object2ObjectEntrySet().getFirst();
                metadata.put(TrinityDiagnosticField.KEY, shortage.getKey());
                metadata.put(TrinityDiagnosticField.REQUIRED, shortage.getValue().required());
                metadata.put(TrinityDiagnosticField.AVAILABLE, shortage.getValue().available());
                metadata.put(TrinityDiagnosticField.MISSING, shortage.getValue().missing());
            }
            return failed(
                    TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
                    INSUFFICIENT_INPUT_KEY,
                    metadata);
        }

        private <T> TrinityAlgorithmResult<T> routeSearchLimit() {
            return failed(
                    TrinityPlanningDiagnosticCode.ORDER_SEARCH_LIMIT,
                    SEARCH_LIMIT_KEY,
                    FastUtilCollections.mapOf(
                            TrinityDiagnosticField.LIMIT, this.routeSearchBudget.limit(),
                            TrinityDiagnosticField.STATES, this.routeSearchBudget.used()));
        }

        private <T> TrinityAlgorithmResult<T> failed(
                                                     TrinityPlanningDiagnosticCode code,
                                                     String translationKey,
                                                     Object2ObjectMap<TrinityDiagnosticField, Object> metadata) {
            return failed(new TrinityPlanningDiagnostic(
                    code,
                    Component.translatable(translationKey),
                    metadata));
        }

        private <T> TrinityAlgorithmResult<T> failed(TrinityPlanningDiagnostic diagnostic) {
            if (diagnostic.code() == TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED) {
                return TrinityAlgorithmResult.failure(diagnostic);
            }
            if (diagnostic.inputShortage().isPresent() || diagnostic.partialPlan().isPresent()) {
                return TrinityAlgorithmResult.failure(diagnostic);
            }
            return TrinityAlgorithmResult.failure(diagnostic.withDetail(partialPlan()));
        }

        private <T> TrinityAlgorithmResult<T> failedNested(TrinityPlanningDiagnostic diagnostic) {
            TrinityPlanningDiagnostic.PartialPlan accumulated = partialPlan();
            TrinityPlanningDiagnostic.PartialPlan progress = diagnostic.partialPlan()
                    .or(() -> diagnostic.inputShortage().map(
                            TrinityDiagnosticMaterialAccumulator::fromShortage))
                    .map(partial -> mergeProgress(accumulated, partial))
                    .orElse(accumulated);
            TrinityPlanningDiagnostic.Detail detail = diagnostic.cycleEvidence().isEmpty() ?
                    progress :
                    new TrinityPlanningDiagnostic.CompositeEvidence(progress, diagnostic.cycleEvidence());
            return TrinityAlgorithmResult.failure(diagnostic.withDetail(detail));
        }

        private static TrinityPlanningDiagnostic.PartialPlan mergeProgress(
                                                                           TrinityPlanningDiagnostic.PartialPlan accumulated,
                                                                           TrinityPlanningDiagnostic.PartialPlan nested) {
            TrinityDiagnosticMaterialAccumulator accumulator = TrinityDiagnosticMaterialAccumulator.create(
                    accumulated);
            accumulator.add(nested);
            return accumulator.toPartialPlan();
        }

        private TrinityPlanningDiagnostic.PartialPlan partialPlan() {
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> emitted = new Object2ObjectLinkedOpenHashMap<>();
            ObjectList<TrinityVariantFiring> selectedFirings = new ObjectArrayList<>();
            this.acyclicFirings.object2ObjectEntrySet().stream()
                    .sorted(Comparator.<Object2ObjectMap.Entry<TrinityPatternVariant, TrinityRankedPatternFiring>>comparingInt(
                            entry -> entry.getValue().rank()).thenComparing(Object2ObjectMap.Entry::getKey))
                    .forEach(entry -> selectedFirings.add(new TrinityVariantFiring(
                            entry.getKey(), entry.getValue().count())));
            this.acyclicFirings.forEach((variant, firing) -> mergeScaled(
                    emitted,
                    variant.outputs(),
                    firing.count()));
            IntSet diagnosticComponents = new IntOpenHashSet();
            this.diagnosticCycles.forEach(cycle -> diagnosticComponents.add(cycle.componentIndex()));
            for (TrinityCycleSelection cycle : this.cycleSolutions) {
                mergeFiringOutputs(emitted, cycle.prefixOrder(), BigInteger.ONE);
                mergeFiringOutputs(emitted, cycle.localOrder(), cycle.repetitions());
                mergeFiringOutputs(emitted, cycle.suffixOrder(), BigInteger.ONE);
                if (!diagnosticComponents.contains(cycle.componentIndex())) {
                    selectedFirings.addAll(cycle.prefixOrder());
                    cycle.localOrder().forEach(firing -> selectedFirings.add(new TrinityVariantFiring(
                            firing.variant(), firing.count().multiply(cycle.repetitions()))));
                    selectedFirings.addAll(cycle.suffixOrder());
                }
            }
            this.diagnosticCycles.forEach(cycle -> cycle.emittedItems().forEach(
                    (key, amount) -> emitted.merge(key, amount, BigInteger::add)));

            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> unresolved = new Object2ObjectLinkedOpenHashMap<>();
            this.inputShortages.forEach((key, requirement) -> unresolved.put(key, requirement.missing()));
            this.unresolvedDemands.forEach((key, amount) -> unresolved.merge(key, amount, BigInteger::max));
            this.demand.forEach((key, amount) -> {
                if (amount.signum() > 0) {
                    unresolved.merge(key, amount, BigInteger::add);
                }
            });
            this.cycleOutputDemands.values().forEach(amounts -> amounts.forEach((key, amount) -> {
                if (amount.signum() > 0) {
                    unresolved.merge(key, amount, BigInteger::max);
                }
            }));
            Object2ObjectLinkedOpenHashMap<AEKey, InputRequirement> exactRequirements = new Object2ObjectLinkedOpenHashMap<>();
            this.inputShortages.forEach((key, requirement) -> {
                if (requirement.missing().equals(unresolved.get(key))) {
                    exactRequirements.put(key, requirement);
                }
            });
            TrinityPlanningDiagnostic.PartialPlan base = new TrinityPlanningDiagnostic.PartialPlan(
                    this.initialInputs,
                    emitted,
                    unresolved,
                    exactRequirements,
                    selectedFirings);
            TrinityDiagnosticMaterialAccumulator accumulator = TrinityDiagnosticMaterialAccumulator.create(base);
            this.diagnosticMaterials.forEach(accumulator::add);
            return accumulator.toPartialPlan();
        }

        private TrinityAlgorithmResult<TrinityGraphDemandSolution> diagnosticFailure() {
            TrinityPlanningDiagnostic root = this.diagnosticRootFailure;
            if (root == null) {
                throw new IllegalStateException("A Trinity diagnostic graph pass requires its original failure");
            }
            TrinityPlanningDiagnostic.PartialPlan materials = partialPlan();
            if (materials.missingItems().isEmpty()) {
                recordUnresolvedMaximum(this.target, this.requestedAmount);
                materials = partialPlan();
            }
            TrinityPlanningDiagnostic.PartialPlan completeMaterials = materials;
            int exactKinds = completeMaterials.inputRequirements().size();
            int unresolvedKinds = (int) completeMaterials.missingItems().keySet().stream()
                    .filter(key -> !completeMaterials.inputRequirements().containsKey(key))
                    .count();
            Object2ObjectLinkedOpenHashMap<TrinityDiagnosticField, Object> metadata = new Object2ObjectLinkedOpenHashMap<>(root.metadata());
            metadata.put(TrinityDiagnosticField.DIAGNOSTIC_EXACT_SHORTAGE_KINDS, exactKinds);
            metadata.put(TrinityDiagnosticField.DIAGNOSTIC_UNRESOLVED_KINDS, unresolvedKinds);
            metadata.put(TrinityDiagnosticField.DIAGNOSTIC_PROVED_CYCLES, this.diagnosticCycles.size());
            metadata.put(
                    TrinityDiagnosticField.DIAGNOSTIC_UNPROVED_CYCLE_COMPONENTS,
                    this.unprovedCycleComponents.size());
            metadata.put(
                    TrinityDiagnosticField.DIAGNOSTIC_CONTINUATION_STATES,
                    Math.max(
                            0,
                            this.routeSearchBudget.used() - this.diagnosticStartedRouteStates));
            if (this.diagnosticCycleProofStop != null) {
                metadata.put(TrinityDiagnosticField.DIAGNOSTIC_CYCLE_PROOF_STOP, this.diagnosticCycleProofStop);
            }
            metadata.put(TrinityDiagnosticField.SHORTAGE_KINDS, exactKinds);
            completeMaterials.inputRequirements().entrySet().stream().findFirst().ifPresent(shortage -> {
                metadata.put(TrinityDiagnosticField.KEY, shortage.getKey());
                metadata.put(TrinityDiagnosticField.REQUIRED, shortage.getValue().required());
                metadata.put(TrinityDiagnosticField.AVAILABLE, shortage.getValue().available());
                metadata.put(TrinityDiagnosticField.MISSING, shortage.getValue().missing());
            });
            TrinityPlanningDiagnostic.Detail detail = this.diagnosticCycles.isEmpty() ?
                    completeMaterials :
                    new TrinityPlanningDiagnostic.CompositeEvidence(completeMaterials, this.diagnosticCycles);
            return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    root.code(),
                    root.message(),
                    metadata,
                    detail, root.work()));
        }

        private void retainDiagnosticMaterial(TrinityPlanningDiagnostic.PartialPlan partial) {
            partial.usedItems().forEach((key, amount) -> {
                BigInteger reserved = reserveFromInventory(key, amount);
                if (!reserved.equals(amount)) {
                    throw new IllegalStateException(
                            "A retained Trinity diagnostic branch exceeded its captured inventory");
                }
            });
            this.diagnosticMaterials.add(new TrinityPlanningDiagnostic.PartialPlan(
                    FastUtilCollections.mapOf(),
                    partial.emittedItems(),
                    partial.missingItems(),
                    partial.inputRequirements(),
                    partial.selectedFirings()));
        }

        private void recordUnresolvedMaximum(AEKey key, BigInteger amount) {
            if (amount.signum() <= 0) {
                return;
            }
            putState(
                    this.unresolvedDemands,
                    key,
                    this.unresolvedDemands.getOrDefault(key, BigInteger.ZERO).max(amount));
        }

        private void recordResidualUnresolved(
                                              AEKey key,
                                              BigInteger required,
                                              Object2ObjectMap<AEKey, BigInteger> provedMissing) {
            BigInteger unresolved = required
                    .subtract(provedMissing.getOrDefault(key, BigInteger.ZERO))
                    .max(BigInteger.ZERO);
            recordUnresolvedMaximum(key, unresolved);
        }

        private static boolean satisfies(
                                         TrinityCycleDiagnosticEvidence evidence,
                                         TrinityCycleDemand demand) {
            if (!evidence.demand().equals(demand)) {
                return false;
            }
            for (Object2ObjectMap.Entry<AEKey, BigInteger> required : demand.requiredNetChangeLowerBounds().object2ObjectEntrySet()) {
                if (evidence.netChange().getOrDefault(required.getKey(), BigInteger.ZERO)
                        .compareTo(required.getValue()) < 0) {
                    return false;
                }
            }
            for (Object2ObjectMap.Entry<AEKey, BigInteger> required : demand.finalBalanceLowerBounds().object2ObjectEntrySet()) {
                BigInteger finalBalance = evidence.initialInputs().getOrDefault(required.getKey(), BigInteger.ZERO)
                        .add(evidence.netChange().getOrDefault(required.getKey(), BigInteger.ZERO));
                if (finalBalance.compareTo(required.getValue()) < 0) {
                    return false;
                }
            }
            return true;
        }

        private void recordShortage(
                                    AEKey key,
                                    BigInteger required,
                                    BigInteger available,
                                    BigInteger missing) {
            InputRequirement added = new InputRequirement(required, available, missing);
            InputRequirement existing = this.inputShortages.get(key);
            putState(
                    this.inputShortages,
                    key,
                    existing == null ? added : new InputRequirement(
                            existing.required().add(added.required()),
                            existing.available().add(added.available()),
                            existing.missing().add(added.missing())));
        }

        private FailureAction failureAction(TrinityAlgorithmResult<?> result) {
            if (result.successful()) {
                throw new IllegalArgumentException("A successful Trinity result cannot become a search failure");
            }
            return new FailureAction(result.diagnostic());
        }

        private void mergeCycleOutputDemand(int component, AEKey key, BigInteger amount) {
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> amounts = this.cycleOutputDemands.get(component);
            if (amounts == null) {
                amounts = new Object2ObjectLinkedOpenHashMap<>();
                putState(this.cycleOutputDemands, component, amounts);
            }
            mergeState(amounts, key, amount);
        }

        private void mergeState(Object2ObjectMap<AEKey, BigInteger> amounts, AEKey key, BigInteger amount) {
            putState(amounts, key, amounts.getOrDefault(key, BigInteger.ZERO).add(amount));
        }

        private <K, V> void putState(Object2ObjectMap<K, V> map, K key, V value) {
            boolean contained = map.containsKey(key);
            V previous = map.get(key);
            this.mutationJournal.record(() -> {
                if (contained) {
                    map.put(key, previous);
                } else {
                    map.remove(key);
                }
            });
            map.put(key, value);
        }

        private <V> void putState(Int2ObjectMap<V> map, int key, V value) {
            boolean contained = map.containsKey(key);
            V previous = map.get(key);
            this.mutationJournal.record(() -> {
                if (contained) {
                    map.put(key, previous);
                } else {
                    map.remove(key);
                }
            });
            map.put(key, value);
        }

        private <E> void addState(ObjectList<E> values, E value) {
            int index = values.size();
            this.mutationJournal.record(() -> values.remove(index));
            values.add(value);
        }

        private void setScheduleStates(int value) {
            int previous = this.scheduleStates;
            this.mutationJournal.record(() -> this.scheduleStates = previous);
            this.scheduleStates = value;
        }

        private void setMipNanos(long value) {
            long previous = this.mipNanos;
            this.mutationJournal.record(() -> this.mipNanos = previous);
            this.mipNanos = value;
        }

        private sealed interface SearchFrame permits SearchCursor, ProducerChoiceFrame {}

        private sealed interface SearchCursor extends SearchFrame
                                              permits ComponentCursor, AcyclicKeyCursor, CycleSupplyCursor, CycleSolveCursor, CycleInputCursor {}

        private record ComponentCursor(int position) implements SearchCursor {}

        private record CycleSupplyCursor(TrinityStronglyConnectedComponent component, int keyIndex, int position)
                implements SearchCursor {}

        private record CycleSolveCursor(TrinityStronglyConnectedComponent component, int position)
                implements SearchCursor {}

        private record AcyclicKeyCursor(
                                        TrinityStronglyConnectedComponent component,
                                        int keyIndex,
                                        int position)
                implements SearchCursor {}

        private record CycleInputCursor(
                                        TrinityStronglyConnectedComponent component,
                                        PreparedCycle prepared,
                                        ObjectList<Object2ObjectMap.Entry<AEKey, BigInteger>> inputs,
                                        int inputIndex,
                                        int position)
                implements SearchCursor {}

        private static final class ProducerChoiceFrame implements SearchFrame {

            private final TrinityStronglyConnectedComponent outputComponent;
            private final AEKey key;
            private final BigInteger outputDemand;
            private final boolean crossBoundaryInput;
            private final ObjectList<TrinityPatternVariant> candidates;
            private final SearchCursor continuation;
            private final int checkpoint;
            private int nextCandidateIndex;
            private @Nullable SearchCursor cycleFallback;
            @Nullable
            private TrinityPlanningDiagnostic bestDiagnostic;

            private ProducerChoiceFrame(
                                        TrinityStronglyConnectedComponent outputComponent,
                                        AEKey key,
                                        BigInteger outputDemand,
                                        boolean crossBoundaryInput,
                                        ObjectList<TrinityPatternVariant> candidates,
                                        SearchCursor continuation,
                                        int checkpoint) {
                this.outputComponent = outputComponent;
                this.key = key;
                this.outputDemand = outputDemand;
                this.crossBoundaryInput = crossBoundaryInput;
                this.candidates = candidates;
                this.continuation = continuation;
                this.checkpoint = checkpoint;
            }

            private void recordFirstFailure(TrinityPlanningDiagnostic diagnostic) {
                if (this.bestDiagnostic == null) {
                    this.bestDiagnostic = diagnostic;
                }
            }
        }

        private sealed interface SearchAction
                                              permits ContinueAction, ChoiceAction, CompleteAction, FailureAction {}

        private record ContinueAction(SearchCursor cursor) implements SearchAction {}

        private record ChoiceAction(ProducerChoiceFrame choice) implements SearchAction {}

        private record CompleteAction(TrinityGraphDemandSolution solution) implements SearchAction {}

        private record FailureAction(TrinityPlanningDiagnostic diagnostic) implements SearchAction {}

        private static final class MutationJournal {

            private final ObjectArrayList<Runnable> undoActions = new ObjectArrayList<>();

            private int checkpoint() {
                return this.undoActions.size();
            }

            private void record(Runnable action) {
                this.undoActions.add(action);
            }

            private void rollback(int checkpoint) {
                if (checkpoint < 0 || checkpoint > this.undoActions.size()) {
                    throw new IllegalArgumentException("A Trinity demand rollback checkpoint is invalid");
                }
                for (int index = this.undoActions.size() - 1; index >= checkpoint; index--) {
                    this.undoActions.remove(index).run();
                }
            }
        }

        private static void mergeFiringOutputs(
                                               Object2ObjectMap<AEKey, BigInteger> target,
                                               ObjectList<TrinityVariantFiring> firings,
                                               BigInteger multiplier) {
            firings.forEach(firing -> mergeScaled(
                    target,
                    firing.variant().outputs(),
                    firing.count().multiply(multiplier)));
        }

        private static void mergeScaled(
                                        Object2ObjectMap<AEKey, BigInteger> target,
                                        Object2ObjectMap<AEKey, BigInteger> amounts,
                                        BigInteger multiplier) {
            amounts.forEach((key, amount) -> target.merge(key, amount.multiply(multiplier), BigInteger::add));
        }
    }

    private static Int2IntMap topologicalPositions(TrinityCraftingTopology topology) {
        Int2IntMap positions = new Int2IntOpenHashMap(topology.topologicalOrder().size());
        positions.defaultReturnValue(-1);
        for (int position = 0; position < topology.topologicalOrder().size(); position++) {
            positions.put(topology.topologicalOrder().getInt(position), position);
        }
        return Int2IntMaps.unmodifiable(positions);
    }

    private static void merge(Object2ObjectMap<AEKey, BigInteger> amounts, AEKey key, BigInteger amount) {
        amounts.merge(key, amount, BigInteger::add);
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

    private record PreparedCycle(
                                 TrinityCycleSelection solution,
                                 Object2ObjectMap<AEKey, BigInteger> internalRequirements,
                                 ObjectSet<AEKey> producibleInputs) {}

    private record CyclePreparation(
                                    Object2ObjectMap<AEKey, BigInteger> internalRequirements,
                                    TrinityCycleDemand demand,
                                    ObjectSet<AEKey> producibleInputs,
                                    @Nullable TrinityCycleUnitProof unitProof) {}

    private enum StepSuccess {
        INSTANCE
    }

    /**
     * Shares a single exact route-state allowance across every speculative branch.
     */
    private static final class RouteSearchBudget {

        private final int limit;
        private final TrinityPlanningControl control;
        private int used;

        private RouteSearchBudget(int limit, TrinityPlanningControl control) {
            if (limit <= 0) {
                throw new IllegalArgumentException("A Trinity route-search budget requires a positive limit");
            }
            this.limit = limit;
            this.control = control;
        }

        @SuppressWarnings("BooleanMethodIsAlwaysInverted")
        private boolean tryConsume() {
            if (this.used >= this.limit) {
                return false;
            }
            this.used = Math.incrementExact(this.used);
            this.control.recordRouteStates(1);
            return true;
        }

        private int limit() {
            return this.limit;
        }

        private int used() {
            return this.used;
        }
    }

    /** Only a proved route rejection permits trying alternatives; incomplete or invalid computations stop. */
    private static boolean canTryAlternative(TrinityPlanningDiagnostic diagnostic) {
        return switch (diagnostic.code()) {
            case INSUFFICIENT_INPUT, MIP_NO_INTEGER_SOLUTION, NO_EXECUTABLE_ORDER, NO_PRODUCTIVE_CYCLE, UNSUPPORTED_PATTERN -> true;
            default -> false;
        };
    }

    private enum StopState {
        RUNNING,
        CANCELLED,
        DEADLINE_EXCEEDED
    }
}
