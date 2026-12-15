package com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.PlanningCachePath;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningCacheStatistics;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningComputationResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanningStatistics;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.projection.TrinityAe2AmountProjection;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgress;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressMeasure;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningStageTimer;
import com.fish_dan_.data_energistics.config.DataEnergisticsConfiguration;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.GenericStack;

import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * Converts one immutable initial request into an executable attempt with cooperative cancellation.
 * <p>
 * Production calculation with exact post-plan CPU-capacity validation and structured outcome logging.
 */
public final class TrinityInitialPlanCalculation {

    /**
     * @param gatewaySupplier lazy access to the server-lifetime cached planning gateway
     * @return stateless calculation composed with the production cached planner
     */
    public static TrinityInitialPlanCalculation create(Supplier<TrinityPlanningGateway> gatewaySupplier) {
        return new TrinityInitialPlanCalculation(gatewaySupplier);
    }

    private final Supplier<TrinityPlanningGateway> gatewaySupplier;

    TrinityInitialPlanCalculation(Supplier<TrinityPlanningGateway> gatewaySupplier) {
        this.gatewaySupplier = gatewaySupplier;
    }

    /**
     * Calculates an executable plan from one immutable server-thread capture.
     *
     * @param request immutable server-thread capture
     * @return executable plan or an explicit non-executable Trinity diagnostic
     */
    public TrinityPlanningAttempt calculate(TrinityInitialPlanningRequest request) throws Exception {
        var timer = DataEnergisticsConfiguration.INSTANCE.dev.logging.trinityPlanningLogging ?
                new TrinityPlanningStageTimer(request.progress()) : null;
        TrinityPlanningComputationResult computation = this.gatewaySupplier.get().calculateTrinity(
                request.input(), timer == null ? request.progress() : timer);
        if (timer != null) {
            var stats = computation.cacheStatistics();
            Data_Energistics.LOGGER.info(
                    "Trinity worker stages us request={}{} unitBuilds={} unitUs={} templateBuilds={} templateUs={}",
                    request.requestId(), timer.finish(System.nanoTime()), stats.cycleUnitBuilds(), stats.cycleUnitBuildNanos() / 1000,
                    stats.mipTemplateBuilds(), stats.mipTemplateBuildNanos() / 1000);
        }
        TrinityAlgorithmResult<TrinityCraftingPlan> result = computation.result();
        if (!result.successful()) {
            TrinityPlanningAttempt failedAttempt = failedAttempt(
                    request,
                    result.diagnostic(),
                    computation.planningNanos());
            logFailure(request, failedAttempt.diagnostic(), computation.cachePath(), computation.cacheStatistics());
            request.progress().publish(TrinityPlanningProgress.withoutUnits(
                    TrinityPlanningProgressPhase.AWAITING_MENU_RESULT,
                    TrinityPlanningProgressMeasure.NONE));
            return failedAttempt;
        }

        TrinityCraftingPlan plan = result.value();
        request.progress().publish(TrinityPlanningProgress.withoutUnits(
                TrinityPlanningProgressPhase.VALIDATING_CPU_CAPACITY,
                TrinityPlanningProgressMeasure.INDETERMINATE));
        if (!request.maxTrinityCapacity().accepts(plan.exactBytes())) {
            TrinityPlanningDiagnostic diagnostic = new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.NO_ELIGIBLE_TRINITY_CPU,
                    Component.translatable(
                            "gui.data_energistics.trinity_planning.cpu_too_small",
                            plan.exactBytes(),
                            request.maxTrinityCapacity().diagnosticValue()),
                    FastUtilCollections.mapOf(
                            TrinityDiagnosticField.PLAN_BYTES, plan.exactBytes(),
                            TrinityDiagnosticField.MAX_TRINITY_BYTES, request.maxTrinityCapacity()));
            logFailure(request, diagnostic, computation.cachePath(), computation.cacheStatistics());
            request.progress().publish(TrinityPlanningProgress.withoutUnits(
                    TrinityPlanningProgressPhase.AWAITING_MENU_RESULT,
                    TrinityPlanningProgressMeasure.NONE));
            return TrinityPlanningAttempt.failure(diagnostic);
        }

        if (DataEnergisticsConfiguration.INSTANCE.dev.logging.trinityPlanningLogging) {
            TrinityPlanningStatistics statistics = plan.statistics();
            TrinityPlanningCacheStatistics cache = computation.cacheStatistics();
            Data_Energistics.LOGGER.info(
                    "Trinity planning selected request={} target={} mode={} revision={} cachePath={} quality={} scc={} variants={} planningNanos={} firstFeasibleNanos={} mipNanos={} scheduleStates={} solverPasses={} solverModels={} jointStates={} routeStates={} seedRetentionKinds={} seedRetentionRequired={} seedRetentionFinal={} seedRefinementPasses={} sharedPatterns={} patternExpansionHits={} patternExpansionMisses={} targetStructureHit={} dagRouteProofHits={} dagRouteHintHits={} cycleUnitProofHits={} mipTemplateHits={} requestInFlightShared={}",
                    request.requestId(),
                    request.input().target(),
                    request.input().quantityMode(),
                    request.input().graph().revision(),
                    computation.cachePath(),
                    statistics.quality(),
                    statistics.sccCount(),
                    statistics.variantCount(),
                    statistics.planningNanos(),
                    statistics.firstFeasibleNanos(),
                    statistics.mipNanos(),
                    statistics.scheduleStates(),
                    statistics.solverPasses(),
                    statistics.solverModels(),
                    statistics.jointStates(),
                    statistics.routeStates(),
                    statistics.seedRetentionKinds(),
                    statistics.seedRetentionRequired(),
                    statistics.seedRetentionFinal(),
                    statistics.seedRefinementPasses(),
                    cache.sharedPatterns(), cache.patternExpansionHits(),
                    cache.patternExpansionMisses(),
                    cache.targetStructureHit(),
                    cache.dagRouteProofHits(),
                    cache.dagRouteHintHits(),
                    cache.cycleUnitProofHits(),
                    cache.mipTemplateHits(),
                    cache.requestInFlightShared());
        }
        request.progress().publish(TrinityPlanningProgress.withoutUnits(
                TrinityPlanningProgressPhase.AWAITING_MENU_RESULT,
                TrinityPlanningProgressMeasure.NONE));
        return TrinityPlanningAttempt.success(plan);
    }

    private static TrinityPlanningAttempt failedAttempt(
                                                        TrinityInitialPlanningRequest request,
                                                        TrinityPlanningDiagnostic diagnostic,
                                                        long planningNanos) {
        if (diagnostic.inputShortage().isEmpty()) {
            return TrinityPlanningAttempt.failure(diagnostic);
        }
        try {
            return TrinityPlanningAttempt.authoritativeSimulation(TrinityDiagnosedCraftingPlan.forInputShortage(
                    new GenericStack(
                            request.input().target(),
                            TrinityAe2AmountProjection.toAe2Amount(request.input().requestedAmount())),
                    request.input().requestedAmount(),
                    diagnostic,
                    planningNanos));
        } catch (ArithmeticException exception) {
            return TrinityPlanningAttempt.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.arithmetic_overflow"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.REASON, exception.getClass())));
        }
    }

    private static void logFailure(
                                   TrinityInitialPlanningRequest request,
                                   TrinityPlanningDiagnostic diagnostic,
                                   PlanningCachePath cachePath,
                                   TrinityPlanningCacheStatistics cache) {
        if (!DataEnergisticsConfiguration.INSTANCE.dev.logging.trinityPlanningLogging) {
            return;
        }
        Data_Energistics.LOGGER.info(
                "Trinity planning stopped request={} target={} mode={} revision={} cachePath={} reason={} metadata={} sharedPatterns={} patternExpansionHits={} patternExpansionMisses={} targetStructureHit={} dagRouteProofHits={} dagRouteHintHits={} cycleUnitProofHits={} mipTemplateHits={} requestInFlightShared={}",
                request.requestId(),
                request.input().target(),
                request.input().quantityMode(),
                request.input().graph().revision(),
                cachePath,
                diagnostic.code(),
                diagnostic.metadata(),
                cache.sharedPatterns(), cache.patternExpansionHits(),
                cache.patternExpansionMisses(),
                cache.targetStructureHit(),
                cache.dagRouteProofHits(),
                cache.dagRouteHintHits(),
                cache.cycleUnitProofHits(),
                cache.mipTemplateHits(),
                cache.requestInFlightShared());
    }
}
