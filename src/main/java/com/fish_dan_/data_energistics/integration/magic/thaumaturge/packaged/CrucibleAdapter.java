package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply.CrucibleEssentiaSupply;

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
        if (!(level.getBlockEntity(operation.position()) instanceof BlockEntityCrucible crucible) || !CrucibleEssentiaSupply.ready(crucible)) return false;
        var holder = level.getRecipeManager().byKey(operation.recipeId()).orElse(null);
        if (holder == null || !(holder.value() instanceof CrucibleRecipe recipe)) return false;
        var player = actor(operation, holder);
        if (player == null || player.isDeadOrDying()) return false;

        var catalyst = ThaumaturgePackagedStacks.items(operation).getFirst();
        if (!recipe.catalyst().test(catalyst) || !PackagedOutputMatching.matches(operation, ThaumaturgePackagedStacks.expected(operation),
                recipe.getResultItem(level.registryAccess())))
            return false;

        var input = new CrucibleRecipeInput(catalyst, crucible.getAspects());
        if (!recipe.matches(input, level)) {
            CrucibleEssentiaSupply.request(operation);
            return false;
        }

        var remainder = NativeRecipeSelection.run(holder, player, () -> crucible.attemptSmeltForAutomation(catalyst, player, output -> {
            operation.delivered(AEItemKey.of(catalyst), catalyst.getCount());
            ThaumaturgePackagedStacks.returned(operation, output);
            operation.complete();
        }, false));
        if (remainder != null && !remainder.isEmpty()) {
            throw new IllegalStateException("Crucible declined a preflighted packaged craft");
        }
        return true;
    }
}
