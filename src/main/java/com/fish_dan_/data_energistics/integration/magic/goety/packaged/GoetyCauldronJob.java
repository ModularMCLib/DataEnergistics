package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern.Pot;

import appeng.api.stacks.AEItemKey;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import com.Polarice3.Goety.common.blocks.BrewCauldronBlock;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity.Mode;
import com.Polarice3.Goety.common.crafting.CauldronRecipe;
import com.Polarice3.Goety.utils.BrewUtils;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** Moves one pot's assets into and out of the native cauldron under its current server-side claim. */
@NullMarked
public final class GoetyCauldronJob {

    private static final String NATIVE_FINISH = "cauldron_finished";
    private static final String COLLECTED = "cauldron_collected";
    private static final String HELD_MATERIALS = "cauldron_held_materials";
    private static final int FULL = GoetyCauldronPattern.BOTTLES_PER_BREW;

    private GoetyCauldronJob() {}

    public static int waterLevel(BrewCauldronBlockEntity cauldron) {
        return cauldron.getBlockState().getValue(BrewCauldronBlock.LEVEL);
    }

    public static boolean idle(BrewCauldronBlockEntity cauldron) {
        return cauldron.mode == Mode.IDLE && cauldron.isEmpty() && cauldron.getCraftContainer().isEmpty() && cauldron.update == 0;
    }

    public static boolean waitingForWater(BrewCauldronBlockEntity cauldron) {
        if (!(cauldron.getLevel() instanceof ServerLevel level) || !idle(cauldron) || waterLevel(cauldron) >= FULL) return false;
        var claims = PackagedMachineClaims.get(level);
        var owner = claims.owner(cauldron.getBlockPos());
        return owner != null && !claims.structureRemoved(owner) && !GoetyPackagedJob.owns(cauldron, owner) &&
                !PackagedRecoveryJournal.get(level).read(owner).contains(NATIVE_FINISH);
    }

    static boolean start(PackagedMachineOperation operation, BrewCauldronBlockEntity cauldron, Pot pot,
                         @Nullable CauldronRecipe recipe, ItemStack expected) {
        var resources = new ObjectArrayList<>(pot.materials());
        resources.add(pot.ladle());
        resources.addAll(pot.containers());
        if (!GoetyPackagedJob.hasInputs(operation, resources)) return GoetyPackagedJob.reject(operation);
        GoetyPackagedJob.install(cauldron, operation);
        cauldron.recipe = recipe;
        var expectedMode = recipe == null ? Mode.BREWING : Mode.CRAFTING;
        try {
            for (var material : pot.materials()) {
                // Native item entities are split and leave their crafting remainder when they enter the pot.
                GoetyPackagedJob.delivered(operation, material);
                GoetyPackagedJob.returned(operation, Pot.remainder(material));
                cauldron.mode = cauldron.insertItem(material.copy());
                if (cauldron.mode != expectedMode || cauldron.getCapacity() > cauldron.getContainerSize()) {
                    return GoetyPackagedJob.reject(operation);
                }
            }
            var assembled = product(cauldron, recipe == null);
            if (!ItemStack.matches(expected, assembled) || (recipe == null && !BrewUtils.hasEffect(assembled))) {
                return GoetyPackagedJob.reject(operation);
            }
            cauldron.brew();
            if (!cauldron.isBrewing && !cauldron.isCrafting) return GoetyPackagedJob.reject(operation);
            GoetyPackagedJob.delivered(operation, pot.ladle());
            GoetyPackagedJob.returned(operation, pot.ladle());
            return true;
        } catch (RuntimeException exception) {
            GoetyPackagedJob.reject(operation);
            throw exception;
        } finally {
            snapshotMaterials(operation, cauldron);
            cauldron.markUpdated();
        }
    }

    private static void snapshotMaterials(PackagedMachineOperation operation, BrewCauldronBlockEntity cauldron) {
        var held = new ObjectArrayList<ItemStack>();
        // Reagents transformed into returned containers cannot also be recovered as full containers.
        for (var stack : cauldron.container) {
            if (!stack.isEmpty() && Pot.remainder(stack).isEmpty()) held.add(stack);
        }
        var crafting = cauldron.getCraftContainer();
        for (int slot = 0; slot < crafting.getContainerSize(); slot++) {
            var stack = crafting.getItem(slot);
            if (!stack.isEmpty() && Pot.remainder(stack).isEmpty()) held.add(stack);
        }
        operation.progress().put(HELD_MATERIALS, GoetyPackagedJob.save(operation.level().registryAccess(), held));
        operation.changed();
    }

    private static ItemStack product(BrewCauldronBlockEntity cauldron, boolean brewing) {
        return brewing ? cauldron.getBrew() : cauldron.getCraftedItem();
    }

    /** Called at the native completion transition, before the block can be removed or the provider can reload. */
    public static void recordCompletion(BrewCauldronBlockEntity cauldron, ServerLevel level, UUID owner) {
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(owner);
        if (evidence.contains(NATIVE_FINISH)) return;
        var result = new CompoundTag();
        result.put("item", product(cauldron, cauldron.mode == Mode.COMPLETED).saveOptional(level.registryAccess()));
        result.putInt("servings", waterLevel(cauldron));
        evidence.put(NATIVE_FINISH, result);
        journal.write(owner, evidence);
    }

    static @Nullable Finished result(PackagedMachineOperation operation) {
        var evidence = PackagedRecoveryJournal.get(operation.level()).read(operation.id());
        if (!evidence.contains(NATIVE_FINISH)) return null;
        var result = evidence.getCompound(NATIVE_FINISH);
        return new Finished(ItemStack.parseOptional(operation.level().registryAccess(), result.getCompound("item")), result.getInt("servings"));
    }

    static void recover(PackagedMachineOperation operation, @Nullable BrewCauldronBlockEntity cauldron, Pot pot) {
        var result = result(operation);
        if (result == null) {
            for (var stack : GoetyPackagedJob.load(operation, HELD_MATERIALS)) GoetyPackagedJob.returned(operation, stack);
            operation.progress().remove(HELD_MATERIALS);
        } else if (!result.product().isEmpty()) {
            // If the native result differs, settle the actual portions with the containers still in custody.
            result.collect(operation, pot);
        }
        if (cauldron != null) reset(operation, cauldron, result != null);
    }

    static void reset(PackagedMachineOperation operation, BrewCauldronBlockEntity cauldron, boolean emptied) {
        int waterBeforeReset = waterLevel(cauldron);
        cauldron.update = 0;
        cauldron.fullReset();
        var state = cauldron.getBlockState();
        operation.level().setBlock(operation.position(),
                state.setValue(BrewCauldronBlock.LEVEL, emptied ? 0 : waterBeforeReset)
                        .setValue(BrewCauldronBlock.FAILED, false).setValue(BrewCauldronBlock.CRAFTING, false),
                Block.UPDATE_ALL);
        GoetyPackagedJob.release(cauldron);
        cauldron.markUpdated();
    }

    record Finished(ItemStack product, int servings) {

        void collect(PackagedMachineOperation operation, Pot pot) {
            if (operation.progress().getBoolean(COLLECTED)) return;
            int count = Math.clamp(servings, 0, FULL);
            if (!pot.containers().isEmpty()) {
                count = Math.min(count, pot.containers().size());
                if (!GoetyPackagedJob.hasInputs(operation, pot.containers().subList(0, count))) {
                    throw new IllegalStateException("Goety output containers have left packaged custody");
                }
                for (int index = 0; index < count; index++) GoetyPackagedJob.delivered(operation, pot.containers().get(index));
            }
            if (count > 0) operation.returned(AEItemKey.of(product), (long) product.getCount() * count);
            operation.progress().putBoolean(COLLECTED, true);
            operation.changed();
        }
    }
}
