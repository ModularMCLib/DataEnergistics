package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorMode;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.crucible.CrucibleEssentiaAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.digitalsupply.DigitalSupplyWater;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import appeng.api.stacks.KeyCounter;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import org.jspecify.annotations.NullMarked;

/** Supplies a boiling crucible when a packaged catalyst is ready and collects essentia from idle crucibles. */
@NullMarked
public final class CrucibleEssentiaSupply {

    private static final String REQUESTED_RECIPE = "crucible_supply_recipe";

    private CrucibleEssentiaSupply() {}

    public static boolean ready(BlockEntityCrucible crucible) {
        return crucible.getHeat() > 150 && crucible.getTank().getFluidAmount() >= 50;
    }

    public static void request(PackagedMachineOperation operation) {
        var journal = PackagedRecoveryJournal.get(operation.level());
        var evidence = journal.read(operation.id());
        if (evidence.contains(REQUESTED_RECIPE)) return;
        evidence.putString(REQUESTED_RECIPE, operation.recipeId().toString());
        journal.write(operation.id(), evidence);
    }

    static void tick(ServerLevel level, BlockEntityCrucible crucible, ConnectorMode mode, DigitalSupplyTransferContext transfer) {
        var claims = PackagedMachineClaims.get(level);
        var owner = claims.owner(crucible.getBlockPos());
        if (owner != null && claims.structureRemoved(owner)) return;
        if (mode.supportsInput()) {
            var tank = crucible.getTank();
            DigitalSupplyWater.supply(transfer, crucible.getBlockPos(), tank.getCapacity() - tank.getFluidAmount(),
                    (amount, simulate) -> amount == 0 ? 0 : tank.fill(new FluidStack(Fluids.WATER, (int) amount),
                            simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE));
        }
        if (owner == null) {
            if (mode.supportsPull() && !crucible.getAspects().isEmpty()) {
                EssentiaLinkTransfer.pullStored(transfer, crucible::getAspects, aspects -> setEssentia(crucible, aspects));
            }
            return;
        }
        if (!mode.supportsInput() || !ready(crucible)) return;

        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(owner);
        if (!evidence.contains(REQUESTED_RECIPE)) return;
        var id = ResourceLocation.parse(evidence.getString(REQUESTED_RECIPE));
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        if (holder == null || !(holder.value() instanceof CrucibleRecipe recipe)) return;
        if (supply(crucible, recipe.aspects(), transfer)) {
            evidence.remove(REQUESTED_RECIPE);
            journal.write(owner, evidence);
        }
    }

    private static boolean supply(BlockEntityCrucible crucible, AspectList cost, DigitalSupplyTransferContext transfer) {
        var held = crucible.getAspects();
        var filled = held;
        var deficits = new KeyCounter();
        for (var entry : cost.entries()) {
            int missing = entry.amount() - held.amountOf(entry.aspect());
            if (missing <= 0) continue;
            var key = ThaumaturgeEssentiaKeys.of(entry.aspect().unwrapKey().orElseThrow());
            if (transfer.simulateNetworkExtract(key, missing) != missing) return false;
            deficits.add(key, missing);
            filled = filled.add(entry.aspect(), missing);
        }
        if (deficits.isEmpty()) return true;

        // Exact batch funding keeps individual aspects from leaking while other aspects are still unavailable.
        var extracted = new KeyCounter();
        try {
            for (var entry : deficits) {
                long amount = transfer.commitNetworkExtract(entry.getKey(), entry.getLongValue());
                if (amount > 0) extracted.add(entry.getKey(), amount);
                if (amount != entry.getLongValue()) return false;
            }
            ((CrucibleEssentiaAccess) crucible).dataEnergistics$setEssentia(filled);
            extracted.reset();
            crucible.setChangedAndSync();
            return true;
        } finally {
            for (var entry : extracted) {
                if (transfer.commitNetworkInsert(entry.getKey(), entry.getLongValue()) != entry.getLongValue()) {
                    throw new IllegalStateException("Could not restore crucible essentia " + entry.getKey().getId() + " at " + crucible.getBlockPos());
                }
            }
        }
    }

    private static void setEssentia(BlockEntityCrucible crucible, AspectList aspects) {
        ((CrucibleEssentiaAccess) crucible).dataEnergistics$setEssentia(aspects);
        crucible.setChangedAndSync();
    }
}
