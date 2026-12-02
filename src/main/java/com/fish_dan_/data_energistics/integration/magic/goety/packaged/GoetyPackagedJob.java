package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedEntityCapture;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

/** Associates native Goety state with the operation that installed it, including after a chunk reload. */
@NullMarked
public final class GoetyPackagedJob {

    private static final String JOB = "data_energistics_goety_job";
    private static final String BRAZIER_FINISHED = "brazier_finished";
    private static final String BRAZIER_REMOVED_ITEMS = "brazier_removed_items";

    private GoetyPackagedJob() {}

    static void install(BlockEntity machine, PackagedMachineOperation operation) {
        var data = new CompoundTag();
        data.putUUID("owner", operation.id());
        data.putString("recipe", operation.recipeId().toString());
        machine.getPersistentData().put(JOB, data);
        machine.setChanged();
    }

    static void release(BlockEntity machine) {
        machine.getPersistentData().remove(JOB);
        machine.setChanged();
    }

    public static @Nullable UUID claimOwner(BlockEntity entity) {
        return entity.getLevel() instanceof ServerLevel level ? PackagedMachineClaims.get(level).owner(entity.getBlockPos()) : null;
    }

    public static boolean owns(BlockEntity entity, UUID owner) {
        var data = entity.getPersistentData().getCompound(JOB);
        return data.hasUUID("owner") && owner.equals(data.getUUID("owner"));
    }

    public static @Nullable ResourceLocation recipe(BlockEntity entity) {
        var persistent = entity.getPersistentData();
        if (!persistent.contains(JOB, Tag.TAG_COMPOUND)) return null;
        var data = persistent.getCompound(JOB);
        if (!data.hasUUID("owner")) return null;
        var owner = claimOwner(entity);
        return owner != null && owner.equals(data.getUUID("owner")) ? ResourceLocation.tryParse(data.getString("recipe")) : null;
    }

    public static boolean retired(BlockEntity entity) {
        if (!(entity.getLevel() instanceof ServerLevel level)) return false;
        var claims = PackagedMachineClaims.get(level);
        var owner = claims.owner(entity.getBlockPos());
        return owner != null && claims.structureRemoved(owner);
    }

    public static void recordBrazierFinished(ServerLevel level, UUID owner) {
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(owner);
        evidence.putBoolean(BRAZIER_FINISHED, true);
        journal.write(owner, evidence);
    }

    public static boolean brazierFinished(ServerLevel level, UUID owner) {
        return PackagedRecoveryJournal.get(level).read(owner).getBoolean(BRAZIER_FINISHED);
    }

    public static void recordBrazierRemoval(ServerLevel level, UUID owner, Iterable<ItemStack> inventory) {
        var stored = new ListTag();
        for (var stack : inventory) {
            if (!stack.isEmpty()) stored.add(stack.save(level.registryAccess()));
        }
        if (stored.isEmpty()) return;
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(owner);
        evidence.put(BRAZIER_REMOVED_ITEMS, stored);
        journal.write(owner, evidence);
    }

    static void recoverBrazierRemoval(PackagedMachineOperation operation) {
        var level = operation.level();
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(operation.id());
        if (!evidence.contains(BRAZIER_REMOVED_ITEMS, Tag.TAG_LIST)) return;
        for (var stack : load(level.registryAccess(), evidence.getList(BRAZIER_REMOVED_ITEMS, Tag.TAG_COMPOUND))) {
            returned(operation, stack);
        }
        evidence.remove(BRAZIER_REMOVED_ITEMS);
        journal.write(operation.id(), evidence);
    }

    static boolean reject(PackagedMachineOperation operation) {
        PackagedMachineClaims.get(operation.level()).retireOperation(operation.id());
        return true;
    }

    static ListTag save(HolderLookup.Provider registries, Iterable<ItemStack> items) {
        var tag = new ListTag();
        for (var item : items) tag.add(item.save(registries));
        return tag;
    }

    static ObjectList<ItemStack> load(PackagedMachineOperation operation, String key) {
        return load(operation.level().registryAccess(), operation.progress().getList(key, Tag.TAG_COMPOUND));
    }

    private static ObjectList<ItemStack> load(HolderLookup.Provider registries, ListTag list) {
        var items = new ObjectArrayList<ItemStack>(list.size());
        for (var tag : list) {
            items.add(ItemStack.parse(registries, tag).orElseThrow());
        }
        return items;
    }

    static boolean hasInputs(PackagedMachineOperation operation, Iterable<ItemStack> resources) {
        var needed = new KeyCounter();
        for (var stack : resources) needed.add(AEItemKey.of(stack), stack.getCount());
        for (var entry : needed) {
            if (operation.available(entry.getKey()).compareTo(BigInteger.valueOf(entry.getLongValue())) < 0) return false;
        }
        return true;
    }

    static void delivered(PackagedMachineOperation operation, ItemStack stack) {
        operation.delivered(AEItemKey.of(stack), stack.getCount());
    }

    static void returned(PackagedMachineOperation operation, ItemStack stack) {
        if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
    }

    static List<ItemEntity> drops(PackagedMachineOperation operation) {
        return operation.level().getEntitiesOfClass(ItemEntity.class, new AABB(operation.position()).inflate(5),
                item -> PackagedEntityCapture.ownedBy(item, operation.id()));
    }

    static void collectDrop(PackagedMachineOperation operation, ItemEntity drop) {
        returned(operation, drop.getItem());
        drop.discard();
    }
}
