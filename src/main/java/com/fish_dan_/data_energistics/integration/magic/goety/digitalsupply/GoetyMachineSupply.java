package com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.integration.ae.ae2.digitalsupply.DigitalSupplyWater;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronJob;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidType;

import com.Polarice3.Goety.common.blocks.BrewCauldronBlock;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity.Mode;
import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.NecroBrazierBlockEntity;
import com.Polarice3.Goety.common.crafting.ModRecipeSerializer;
import com.Polarice3.Goety.utils.SEHelper;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/** Computes outstanding native costs before refilling loaded cages around a single machine. */
@NullMarked
final class GoetyMachineSupply {

    private static final long TRANSFER_LIMIT = 256;

    private GoetyMachineSupply() {}

    static void fillWater(ServerLevel level, BrewCauldronBlockEntity cauldron, DigitalSupplyTransferContext transfer) {
        if (!GoetyCauldronJob.waitingForWater(cauldron)) return;
        var pos = cauldron.getBlockPos();
        DigitalSupplyWater.supply(transfer, pos, FluidType.BUCKET_VOLUME, (amount, simulate) -> {
            if (amount != FluidType.BUCKET_VOLUME || !GoetyCauldronJob.waitingForWater(cauldron)) return 0;
            if (simulate) return amount;
            return level.setBlock(pos, cauldron.getBlockState().setValue(BrewCauldronBlock.LEVEL, GoetyCauldronPattern.BOTTLES_PER_BREW),
                    Block.UPDATE_ALL) ? amount : 0;
        });
    }

    static int cauldronDemand(ServerLevel level, BrewCauldronBlockEntity cauldron) {
        if (cauldron.mode == Mode.CRAFTING) {
            var recipe = cauldron.getRecipe();
            if (recipe != null && (cauldron.isCrafting || recipe.matches(cauldron.getCraftContainer(), level))) {
                return Math.max(0, recipe.getSoulCost() - cauldron.soulTime);
            }
        }
        if (cauldron.mode == Mode.BREWING) {
            return Math.max(0, cauldron.getBrewCost() - cauldron.soulTime);
        }
        return 0;
    }

    static int brazierDemand(ServerLevel level, NecroBrazierBlockEntity brazier) {
        if (brazier.isEmpty() || !level.getBiome(brazier.getBlockPos()).is(Biomes.DEEP_DARK)) return 0;
        var recipe = brazier.getRecipe();
        if (recipe == null) {
            var input = CraftingInput.of(brazier.getContainer().getContainerSize(), 1, brazier.getItems());
            var holder = level.getRecipeManager().getRecipeFor(ModRecipeSerializer.BRAZIER_TYPE.get(), input, level).orElse(null);
            if (holder == null) return 0;
            recipe = holder.value();
        }
        return Math.max(0, recipe.getSoulCost() - brazier.currentTime);
    }

    static void fillSouls(ServerLevel level, BlockEntity machine, int remaining, DigitalSupplyTransferContext transfer) {
        if (remaining <= 0) return;
        var sources = GoetyCandleSouls.cages(level, machine.getBlockPos());
        var players = new ObjectOpenHashSet<UUID>();
        long missing = remaining;
        var iterator = sources.iterator();
        while (iterator.hasNext()) {
            CursedCageBlockEntity cage = iterator.next();
            var owner = cage.getOwner();
            if (owner != null && SEHelper.getSEActive(owner) && !players.add(owner.getUUID())) {
                iterator.remove();
                continue;
            }
            missing -= Math.max(0, cage.getSouls());
            if (missing <= 0) return;
        }
        long budget = Math.min(missing, TRANSFER_LIMIT);
        for (var cage : sources) {
            long desired = Math.max(0, cage.getSouls()) + missing;
            var moved = transfer.networkToTarget(GoetySoulKey.INSTANCE, budget,
                    (amount, simulate) -> GoetyDigitalSupplyAdapter.changeSouls(cage, amount, desired, simulate));
            if (!moved.completed()) throw new IllegalStateException("Could not restore unaccepted Goety souls from " + cage.getBlockPos());
            missing -= moved.transferred();
            budget -= moved.transferred();
            if (budget == 0) break;
        }
    }
}
