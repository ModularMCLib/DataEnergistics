package com.fish_dan_.data_energistics.common.crafting.packaged.execution;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;

import appeng.api.stacks.AEItemKey;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import it.unimi.dsi.fastutil.longs.LongList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Associates real machine parts with a persisted packaged operation on the server thread. */
@NullMarked
public final class PackagedBlockJob {

    private static final String TAG = "data_energistics_native_packaged_job";

    private PackagedBlockJob() {}

    public static void mark(BlockEntity entity, PackagedMachineOperation operation) {
        setJob(entity, operation.id(), new CompoundTag());
    }

    public static CompoundTag markController(BlockEntity entity, PackagedMachineOperation operation, LongList positions) {
        var job = new CompoundTag();
        job.putString("recipe", operation.recipeId().toString());
        job.putLongArray("positions", positions.toLongArray());
        setJob(entity, operation.id(), job);
        return job;
    }

    private static void setJob(BlockEntity entity, UUID operation, CompoundTag job) {
        job.putUUID("operation", operation);
        entity.getPersistentData().put(TAG, job);
        entity.setChanged();
    }

    public static boolean owns(BlockEntity entity, UUID operation) {
        return entity.getPersistentData().get(TAG) instanceof CompoundTag tag && tag.hasUUID("operation") && tag.getUUID("operation").equals(operation);
    }

    public static @Nullable CompoundTag active(BlockEntity entity, ServerLevel level) {
        if (!(entity.getPersistentData().get(TAG) instanceof CompoundTag tag) || !tag.hasUUID("operation")) return null;
        return tag.getUUID("operation").equals(PackagedMachineClaims.get(level).owner(entity.getBlockPos())) ? tag : null;
    }

    public static boolean ready(ServerLevel level, CompoundTag job) {
        return job.getBoolean("ready") && !job.getBoolean("finished") && !PackagedMachineClaims.get(level).structureRemoved(job.getUUID("operation")) && loaded(level, job);
    }

    public static ResourceLocation recipe(CompoundTag job) {
        return ResourceLocation.parse(job.getString("recipe"));
    }

    public static boolean loaded(ServerLevel level, long[] positions) {
        for (long pos : positions) {
            if (!level.isLoaded(BlockPos.of(pos))) return false;
        }
        return true;
    }

    public static boolean loaded(ServerLevel level, CompoundTag job) {
        return loaded(level, job.getLongArray("positions"));
    }

    public static void clear(BlockEntity part) {
        part.getPersistentData().remove(TAG);
        part.setChanged();
    }

    public static void deliver(PackagedMachineOperation operation, ItemStack stack) {
        if (!stack.isEmpty()) operation.delivered(AEItemKey.of(stack), stack.getCount());
    }

    public static void collect(PackagedMachineOperation operation, ItemStack stack) {
        if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
    }
}
