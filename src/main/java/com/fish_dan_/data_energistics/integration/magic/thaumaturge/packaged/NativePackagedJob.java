package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedEntityCapture;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Keeps a native job tied to its block entity across chunk reloads and records the actual finished stack. */
@NullMarked
public final class NativePackagedJob {

    private static final String OWNER = "data_energistics_thaumaturge_job";
    private static final String PRODUCT = "native_product";

    private NativePackagedJob() {}

    public static @Nullable UUID owner(ServerLevel level, BlockEntity machine) {
        var data = machine.getPersistentData();
        if (!data.hasUUID(OWNER)) return null;
        var operation = data.getUUID(OWNER);
        return operation.equals(PackagedMachineClaims.get(level).owner(machine.getBlockPos())) ? operation : null;
    }

    static boolean owns(BlockEntity entity, UUID operation) {
        var data = entity.getPersistentData();
        return data.hasUUID(OWNER) && operation.equals(data.getUUID(OWNER));
    }

    static void claim(BlockEntity entity, UUID operation) {
        entity.getPersistentData().putUUID(OWNER, operation);
        entity.setChanged();
    }

    static void release(BlockEntity entity) {
        entity.getPersistentData().remove(OWNER);
        entity.setChanged();
    }

    public static void recordProduct(ServerLevel level, UUID operation, ItemStack product) {
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(operation);
        evidence.put(PRODUCT, product.saveOptional(level.registryAccess()));
        journal.write(operation, evidence);
    }

    static boolean finished(CompoundTag evidence) {
        return evidence.contains(PRODUCT);
    }

    static ItemStack product(PackagedMachineOperation operation, CompoundTag evidence) {
        return ItemStack.parseOptional(operation.level().registryAccess(), evidence.getCompound(PRODUCT));
    }

    static void collectDrops(PackagedMachineOperation operation) {
        for (var entity : operation.level().getEntitiesOfClass(ItemEntity.class, new AABB(operation.position()).inflate(16),
                candidate -> PackagedEntityCapture.ownedBy(candidate, operation.id()))) {
            ThaumaturgePackagedStacks.returned(operation, entity.getItem());
            entity.discard();
        }
    }
}
