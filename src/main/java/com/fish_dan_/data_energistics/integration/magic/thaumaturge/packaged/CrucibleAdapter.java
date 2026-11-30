package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipeInput;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Sends a packaged catalyst through the boiling crucible's native crafting path. */
@NullMarked
public final class CrucibleAdapter extends CrucibleRecipeAdapter {

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("thaumaturge_crucible");
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof BlockEntityCrucible;
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        return recognizes(level, position) ? prepareRecipe(level, recipeId, pattern, inputs) : null;
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        if (!(level.getBlockEntity(operation.position()) instanceof BlockEntityCrucible crucible) || crucible.getHeat() <= 150 || crucible.getTank().getFluidAmount() < 50) return false;
        var holder = level.getRecipeManager().byKey(operation.recipeId()).orElse(null);
        if (holder == null || !(holder.value() instanceof CrucibleRecipe recipe)) return false;
        var player = actor(operation, holder);
        if (player == null || player.isDeadOrDying()) return false;

        var catalyst = ThaumaturgePackagedStacks.items(operation).getFirst();
        var combined = crucible.getAspects();
        for (var cost : recipe.aspects().entries()) {
            int missing = cost.amount() - combined.amountOf(cost.aspect());
            if (missing <= 0) continue;
            var key = ThaumaturgeEssentiaKeys.of(cost.aspect());
            if (key == null || operation.available(key).longValueExact() < missing) return false;
            combined = combined.add(cost.aspect(), missing);
        }
        var input = new CrucibleRecipeInput(catalyst, combined);
        if (!recipe.matches(input, level) || !PackagedOutputMatching.matches(operation, ThaumaturgePackagedStacks.expected(operation),
                recipe.assemble(input, level.registryAccess())))
            return false;

        for (var cost : recipe.aspects().entries()) {
            int missing = cost.amount() - crucible.getAspects().amountOf(cost.aspect());
            if (missing > 0) {
                int accepted = crucible.addAspects(cost.aspect(), missing);
                if (accepted != missing) throw new IllegalStateException("Crucible rejected the prepared essentia");
                operation.delivered(ThaumaturgeEssentiaKeys.of(cost.aspect().unwrapKey().orElseThrow()), accepted);
            }
        }

        var remainder = NativeRecipeSelection.run(holder, player, () -> crucible.attemptSmeltForAutomation(catalyst, player, output -> {
            operation.delivered(AEItemKey.of(catalyst), catalyst.getCount());
            ThaumaturgePackagedStacks.returned(operation, output);
            ThaumaturgePackagedStacks.returnUnusedEssentia(operation);
            operation.complete();
        }, false));
        if (remainder != null && !remainder.isEmpty()) {
            throw new IllegalStateException("Crucible declined a preflighted packaged craft");
        }
        return true;
    }
}
