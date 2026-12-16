package com.fish_dan_.data_energistics.common.menu.crafting.tree.session;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.projection.CraftingPlanGraphProjection;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway.TrinityDiagnosedCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.TrinityCraftingPlanSummaryProjection;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.TrinityCraftingCycleSummaryProjection;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleSummary;
import com.fish_dan_.data_energistics.integration.ae.ae2.accessor.crafting.CraftingPlanTiming;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.KeyCounter;
import appeng.menu.me.crafting.CraftingPlanSummary;

import net.minecraft.Util;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/** A complete authoritative outcome plus its optional, independently fallible visualization. */
public record CraftingPlanTreeResult(ICraftingPlan plan, CraftingPlanSummary summary,
                                     @Nullable TrinityCraftingCycleSummary cycles, long planningNanos,
                                     @Nullable CraftingPlanGraph graph, Component graphError,
                                     @Nullable Future<CraftingPlanGraph> pendingGraph) {

    public CraftingPlanTreeResult(ICraftingPlan plan, CraftingPlanSummary summary,
                                  @Nullable TrinityCraftingCycleSummary cycles, long planningNanos,
                                  @Nullable CraftingPlanGraph graph, Component graphError) {
        this(plan, summary, cycles, planningNanos, graph, graphError, null);
    }

    /** Replanning inside the tree also publishes the summary before its visualization completes. */
    public static CraftingPlanTreeResult create(ICraftingPlan plan, CraftingPlanTreeRequest request,
                                                IGrid grid, IActionSource source) {
        var available = grid.getStorageService().getInventory().getAvailableStacks();
        CraftingPlanSummary summary;
        TrinityCraftingCycleSummary cycles = null;
        long nanos = plan instanceof CraftingPlanTiming timing ? timing.dataEnergistics$calculationNanos() : 0L;
        if (plan instanceof TrinityCraftingPlan trinity) {
            var confirmation = TrinityCraftingPlanSummaryProjection.create(trinity, available);
            summary = confirmation.nativeSummary();
            cycles = confirmation.cycles();
            nanos = trinity.statistics().planningNanos();
        } else if (plan instanceof TrinityDiagnosedCraftingPlan diagnosed) {
            nanos = diagnosed.calculationNanos();
            if (diagnosed.ae2FallbackEstimate()) {
                summary = CraftingPlanSummary.fromJob(grid, source, diagnosed.delegate());
            } else {
                summary = TrinityCraftingPlanSummaryProjection.createDiagnostic(diagnosed);
                cycles = TrinityCraftingCycleSummaryProjection.create(diagnosed, available);
            }
        } else {
            summary = CraftingPlanSummary.fromJob(grid, source, plan);
        }
        return fromConfirmation(plan, request, summary, cycles, available, nanos);
    }

    /** Starts one optional projection per result. Only detached planning data may cross the thread boundary. */
    public static CraftingPlanTreeResult fromConfirmation(ICraftingPlan plan, CraftingPlanTreeRequest request,
                                                          CraftingPlanSummary summary, @Nullable TrinityCraftingCycleSummary cycles,
                                                          KeyCounter available, long nanos) {
        try {
            var build = CraftingPlanGraphProjection.prepare(plan, request.quantityMode(), request.amount(), available, nanos);
            var pending = new FutureTask<>(build::get);
            Util.backgroundExecutor().execute(pending);
            return new CraftingPlanTreeResult(plan, summary, cycles, nanos, null, Component.empty(), pending);
        } catch (RuntimeException failure) {
            Data_Energistics.LOGGER.error("Cannot project crafting plan tree for player={} target={}",
                    request.playerId(), request.target(), failure);
            return new CraftingPlanTreeResult(plan, summary, cycles, nanos, null, Component.translatable("gui.data_energistics.plan_tree.graph_failed"));
        }
    }

    CraftingPlanTreeResult pollGraph() {
        if (pendingGraph == null || !pendingGraph.isDone()) return this;
        try {
            return new CraftingPlanTreeResult(plan, summary, cycles, planningNanos, pendingGraph.get(), Component.empty());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return this;
        } catch (ExecutionException | CancellationException failure) {
            Data_Energistics.LOGGER.error("Failed to build plan tree for {}", plan.finalOutput(), failure);
            return new CraftingPlanTreeResult(plan, summary, cycles, planningNanos, null, Component.translatable("gui.data_energistics.plan_tree.graph_failed"));
        }
    }
}
