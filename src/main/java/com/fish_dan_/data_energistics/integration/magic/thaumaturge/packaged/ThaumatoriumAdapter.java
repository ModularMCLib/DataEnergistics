package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatorium;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatoriumTop;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Queues one crucible recipe and collects the native Thaumatorium's product. */
@NullMarked
public final class ThaumatoriumAdapter extends CrucibleRecipeAdapter {

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("thaumaturge_thaumatorium");
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(Data_Energistics.id("thaumaturge:thaumatorium"));
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof BlockEntityThaumatorium && level.getBlockEntity(position.above()) instanceof BlockEntityThaumatoriumTop && level.getBlockEntity(position.below()) instanceof BlockEntityCrucible;
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!recognizes(level, position) || !(level.getBlockEntity(position) instanceof BlockEntityThaumatorium tower) || !tower.queue().isEmpty() || !tower.essentia().isEmpty() || !tower.catalystStack().isEmpty()) return null;
        return prepareRecipe(level, recipeId, pattern, inputs);
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        return LongList.of(position.asLong(), position.above().asLong(), position.below().asLong());
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        var pos = operation.position();
        if (!(level.getBlockEntity(pos) instanceof BlockEntityThaumatorium tower)) return false;
        var holder = level.getRecipeManager().byKey(operation.recipeId()).orElse(null);
        var evidence = PackagedRecoveryJournal.get(level).read(operation.id());
        if (NativePackagedJob.finished(evidence)) {
            var product = NativePackagedJob.product(operation, evidence);
            if (!PackagedOutputMatching.matches(operation, ThaumaturgePackagedStacks.expected(operation), product)) {
                PackagedMachineClaims.get(level).retireOperation(operation.id());
                return true;
            }
            ThaumaturgePackagedStacks.returned(operation, product);
            ((ThaumatoriumAccess) (Object) tower).dataEnergistics$removeRecipe(operation.recipeId());
            NativePackagedJob.release(tower);
            operation.complete();
            return true;
        }

        if (holder == null || !(holder.value() instanceof CrucibleRecipe recipe)) {
            PackagedMachineClaims.get(level).retireOperation(operation.id());
            return true;
        }
        if (!operation.progress().getBoolean("started")) {
            if (!tower.queue().isEmpty() || !tower.essentia().isEmpty() || !tower.catalystStack().isEmpty()) return false;
            var player = actor(operation, holder);
            if (player == null) return false;
            var catalyst = ThaumaturgePackagedStacks.items(operation).getFirst();
            if (!recipe.catalyst().test(catalyst)) return false;
            NativeRecipeSelection.run(holder, player, () -> {
                tower.toggleRecipe(level, player, holder.id());
                return null;
            });
            if (!tower.queue().contains(holder.id())) return false;
            NativePackagedJob.claim(tower, operation.id());
            tower.catalyst().setStackInSlot(0, catalyst);
            operation.delivered(AEItemKey.of(catalyst), catalyst.getCount());
            operation.progress().putBoolean("started", true);
            operation.changed();
            return true;
        }
        if (!tower.queue().contains(holder.id()) || tower.catalystStack().isEmpty()) {
            PackagedMachineClaims.get(level).retireOperation(operation.id());
            return true;
        }
        return false;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        var level = operation.level();
        var evidence = PackagedRecoveryJournal.get(level).read(operation.id());
        BlockEntityThaumatorium tower = level.getBlockEntity(operation.position()) instanceof BlockEntityThaumatorium current && NativePackagedJob.owns(current, operation.id()) ? current : null;
        if (NativePackagedJob.finished(evidence)) {
            ThaumaturgePackagedStacks.returned(operation, NativePackagedJob.product(operation, evidence));
        } else if (tower != null && operation.progress().getBoolean("started")) {
            var catalyst = ThaumaturgePackagedStacks.items(operation).getFirst();
            if (ItemStack.matches(catalyst, tower.catalystStack())) {
                ThaumaturgePackagedStacks.returned(operation, tower.catalyst().extractItem(0, catalyst.getCount(), false));
            }
        }
        if (tower != null) {
            ((ThaumatoriumAccess) (Object) tower).dataEnergistics$removeRecipe(operation.recipeId());
            NativePackagedJob.release(tower);
        }
        NativePackagedJob.collectDrops(operation);
        return true;
    }
}
