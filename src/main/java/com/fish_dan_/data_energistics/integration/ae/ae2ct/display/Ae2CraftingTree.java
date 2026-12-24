package com.fish_dan_.data_energistics.integration.ae.ae2ct.display;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;

import appeng.api.stacks.GenericStack;
import appeng.menu.me.crafting.CraftingPlanSummary;

import com.neuvillette.ae2ct.api.ICraftingPlanSummary;
import org.jetbrains.annotations.ApiStatus;

/** Supplies AE2 Crafting Tree data for summaries that Trinity builds itself. */
@ApiStatus.Internal
public final class Ae2CraftingTree {

    private Ae2CraftingTree() {}

    public static void attach(CraftingPlanSummary summary, TrinityCraftingPlan plan) {
        if (MOD.AE2_CRAFTING_TREE.isLoaded()) Extension.attach(summary, plan);
    }

    public static void attachDiagnostic(CraftingPlanSummary summary, GenericStack output) {
        if (MOD.AE2_CRAFTING_TREE.isLoaded()) Extension.attachDiagnostic(summary, output);
    }

    public static void copy(CraftingPlanSummary source, CraftingPlanSummary target) {
        if (MOD.AE2_CRAFTING_TREE.isLoaded()) Extension.copy(source, target);
    }

    // Keep AE2CT types in a class that only loads when the optional mod is installed.
    private static final class Extension {

        private static void attach(CraftingPlanSummary summary, TrinityCraftingPlan plan) {
            if (summary instanceof ICraftingPlanSummary tree) {
                tree.setJob(TrinityCraftingTreeProjection.create(plan));
            }
        }

        private static void attachDiagnostic(CraftingPlanSummary summary, GenericStack output) {
            if (summary instanceof ICraftingPlanSummary tree) {
                tree.setJob(TrinityCraftingTreeProjection.createDiagnostic(output));
            }
        }

        private static void copy(CraftingPlanSummary source, CraftingPlanSummary target) {
            if (source instanceof ICraftingPlanSummary tree && target instanceof ICraftingPlanSummary copy) {
                copy.setJob(tree.getJob());
            }
        }
    }
}
