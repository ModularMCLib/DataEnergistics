package com.fish_dan_.data_energistics.common.menu.crafting.projection;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway.TrinityDiagnosedCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.projection.TrinityAe2AmountProjection;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleSummary;

import appeng.api.stacks.AEKey;
import appeng.menu.me.crafting.CraftingPlanSummary;
import appeng.menu.me.crafting.CraftingPlanSummaryEntry;

import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;

import java.math.BigInteger;

/**
 * Projects Trinity plans and standalone diagnostics into AE2's native confirmation counters.
 */
public final class TrinityCraftingPlanSummaryProjection {

    private TrinityCraftingPlanSummaryProjection() {}

    /**
     * Maps external inputs to stored amounts and every pattern-declared output to the amount still to be crafted.
     *
     * @param plan validated executable Trinity plan
     * @return native AE2 confirmation summary
     */
    public static CraftingPlanSummary create(TrinityCraftingPlan plan) {
        var stored = plan.initialExpectedInputs();
        var crafted = plan.plannedOutputs();
        var entries = new ObjectArrayList<CraftingPlanSummaryEntry>(stored.size() + crafted.size());
        stored.forEach((key, amount) -> entries.add(new CraftingPlanSummaryEntry(key, 0L,
                TrinityAe2AmountProjection.toAe2Amount(amount),
                TrinityAe2AmountProjection.toAe2Amount(crafted.getOrDefault(key, BigInteger.ZERO)))));
        crafted.forEach((key, amount) -> {
            if (!stored.containsKey(key)) {
                entries.add(new CraftingPlanSummaryEntry(key, 0L, 0L, TrinityAe2AmountProjection.toAe2Amount(amount)));
            }
        });
        entries.sort(null);
        return new CraftingPlanSummary(plan.bytes(), false, new ObjectImmutableList<>(entries));
    }

    /**
     * Projects exact shortages and zero-counter unresolved rows without using AE2's concrete-plan summary path.
     *
     * @param plan standalone exact Trinity shortage diagnostic
     * @return native AE2 confirmation summary
     */
    public static CraftingPlanSummary createDiagnostic(TrinityDiagnosedCraftingPlan plan) {
        if (plan.ae2FallbackEstimate()) {
            throw new IllegalArgumentException("An AE2 fallback diagnostic must use its native delegate summary");
        }
        Object2ObjectLinkedOpenHashMap<AEKey, Amounts> amounts = new Object2ObjectLinkedOpenHashMap<>();
        TrinityPlanningDiagnostic diagnostic = plan.diagnostic();
        if (diagnostic.inputShortage().isPresent()) {
            TrinityPlanningDiagnostic.InputShortage shortage = diagnostic.inputShortage().orElseThrow();
            Amounts shortageAmounts = amounts.computeIfAbsent(shortage.key(), ignored -> new Amounts());
            shortageAmounts.addStored(shortage.available());
            shortageAmounts.addMissing(shortage.missing());
        } else if (diagnostic.partialPlan().isPresent()) {
            TrinityPlanningDiagnostic.PartialPlan partial = diagnostic.partialPlan().orElseThrow();
            partial.usedItems().forEach((key, amount) -> amounts
                    .computeIfAbsent(key, ignored -> new Amounts())
                    .addStored(amount));
            partial.emittedItems().forEach((key, amount) -> amounts
                    .computeIfAbsent(key, ignored -> new Amounts())
                    .addCrafting(amount));
            partial.inputRequirements().forEach((key, requirement) -> amounts
                    .computeIfAbsent(key, ignored -> new Amounts())
                    .addMissing(requirement.missing()));
            partial.missingItems().keySet().stream()
                    .filter(key -> !partial.inputRequirements().containsKey(key))
                    .forEach(key -> amounts.computeIfAbsent(key, ignored -> new Amounts()));
        } else {
            amounts.computeIfAbsent(plan.finalOutput().what(), ignored -> new Amounts());
        }
        return summarize(plan.bytes(), true, amounts);
    }

    /**
     * Groups material rows by diagnostic and earliest related cycle, preserving the existing order within each group.
     */
    public static CraftingPlanSummary orderMaterials(CraftingPlanSummary plan, TrinityCraftingCycleSummary summary) {
        var groups = new Int2ObjectAVLTreeMap<ObjectArrayList<CraftingPlanSummaryEntry>>();
        for (var entry : plan.getEntries()) {
            var key = entry.getWhat();
            var exact = summary.exactPlanAmounts(key).orElse(null);
            boolean missing = exact == null ?
                    entry.getMissingAmount() > 0 || summary.exactShortage(key).isPresent() : exact.missing().signum() > 0;
            int group;
            if (missing) {
                group = -2;
            } else if (summary.unresolvedDemand(key).isPresent()) {
                group = -1;
            } else {
                var cycles = summary.contributionsFor(key);
                group = cycles.isEmpty() ? Integer.MAX_VALUE : cycles.getFirst().displayOrdinal();
            }
            groups.computeIfAbsent(group, ignored -> new ObjectArrayList<>()).add(entry);
        }
        if (groups.size() <= 1) return plan;
        var entries = new ObjectArrayList<CraftingPlanSummaryEntry>(plan.getEntries().size());
        groups.values().forEach(entries::addAll);
        return new CraftingPlanSummary(plan.getUsedBytes(), plan.isSimulation(), new ObjectImmutableList<>(entries));
    }

    private static CraftingPlanSummary summarize(long bytes,
                                                 boolean simulation,
                                                 Object2ObjectLinkedOpenHashMap<AEKey, Amounts> amounts) {
        ObjectArrayList<CraftingPlanSummaryEntry> entries = new ObjectArrayList<>(amounts.size());
        amounts.forEach((key, value) -> entries.add(new CraftingPlanSummaryEntry(
                key,
                TrinityAe2AmountProjection.toAe2Amount(value.missing),
                TrinityAe2AmountProjection.toAe2Amount(value.stored),
                TrinityAe2AmountProjection.toAe2Amount(value.crafting))));
        entries.sort(null);
        return new CraftingPlanSummary(bytes, simulation, new ObjectImmutableList<>(entries));
    }

    private static final class Amounts {

        private BigInteger missing = BigInteger.ZERO;
        private BigInteger stored = BigInteger.ZERO;
        private BigInteger crafting = BigInteger.ZERO;

        private void addMissing(BigInteger amount) {
            this.missing = this.missing.add(amount);
        }

        private void addStored(BigInteger amount) {
            this.stored = this.stored.add(amount);
        }

        private void addCrafting(BigInteger amount) {
            this.crafting = this.crafting.add(amount);
        }
    }
}
