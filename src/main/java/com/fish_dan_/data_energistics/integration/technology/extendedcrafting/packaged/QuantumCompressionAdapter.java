package com.fish_dan_.data_energistics.integration.technology.extendedcrafting.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedBatchPattern;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.blakebr0.extendedcrafting.api.crafting.ICompressorRecipe;
import com.blakebr0.extendedcrafting.init.ModRecipeTypes;
import com.blakebr0.extendedcrafting.tileentity.CompressorTileEntity;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;

/**
 * Native quantum compression with a borrowed catalyst and bounded inventory transfers.
 */
@NullMarked
public final class QuantumCompressionAdapter implements PackagedMachineAdapter {

    static final ResourceLocation RECIPE_TYPE = Data_Energistics.id("extendedcrafting:compressor");

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("extended_crafting_quantum_compression");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return ObjectSet.of(RECIPE_TYPE);
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(RECIPE_TYPE);
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return machine(level, position) != null;
    }

    @Override
    public boolean supportsReusableInputs() {
        return true;
    }

    @Override
    public long reusableBatchCapacity(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                      IPatternDetails pattern, KeyCounter[] prototype) {
        var tile = machine(level, position);
        var holder = level.getRecipeManager().byKey(recipeId);
        if (tile == null || holder.isEmpty() || !(holder.get().value() instanceof ICompressorRecipe recipe)) return 0;
        int required = recipe.getCount(0);
        if (required <= 0) return 0;
        return tile.isLimitingInput() ? 1 : Integer.MAX_VALUE / required;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack encodedPattern) {
        var holder = level.getRecipeManager().byKey(recipeId);
        var processing = encodedPattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder.isEmpty() || !(holder.get().value() instanceof ICompressorRecipe recipe) || processing == null)
            return null;
        var completion = QuantumCompressionInputs.completeEncoding(level, recipe, processing.sparseInputs());
        if (completion == null) return null;
        var plan = completion.plan();
        ItemStack result = recipe.assemble(plan.craftingInput(), level.registryAccess());
        if (result.isEmpty()) return null;
        var primary = new GenericStack(AEItemKey.of(result), result.getCount());
        var outputs = plan.hasSeparateCatalyst(level, recipe) ?
                List.of(primary) : List.of(primary, new GenericStack(plan.catalyst(), 1));
        ItemStack copy = encodedPattern.copy();
        copy.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(completion.sparseInputs(), outputs));
        return copy;
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face,
                                         ResourceLocation recipeId, IPatternDetails pattern, KeyCounter[] inputs) {
        var tile = machine(level, position);
        var holder = level.getRecipeManager().byKey(recipeId);
        if (tile == null || !empty(tile) || holder.isEmpty() || !(holder.get().value() instanceof ICompressorRecipe recipe))
            return null;
        long crafts = pattern instanceof PackagedBatchPattern batch ? batch.count() : 1;
        if (crafts > 1 && tile.isLimitingInput()) return null;
        var plan = QuantumCompressionInputs.match(level, recipe, inputs, crafts);
        if (plan == null) return null;
        var prepared = prepare(level, recipeId, pattern, plan, crafts);
        // For a one-item recipe accepting either assignment, the declared return identifies the catalyst.
        if (prepared == null && crafts == 1 && plan.required() == 1 && !plan.material().equals(plan.catalyst())) {
            return prepare(level, recipeId, pattern, plan.reversed(), crafts);
        }
        return prepared;
    }

    private static @Nullable CompoundTag prepare(ServerLevel level, ResourceLocation recipeId, IPatternDetails pattern,
                                                 QuantumCompressionInputs plan, long crafts) {
        var input = plan.craftingInput();
        var selected = level.getRecipeManager().getRecipeFor(ModRecipeTypes.COMPRESSOR.get(), input, level);
        if (selected.isEmpty() || !selected.get().id().equals(recipeId)) return null;
        ItemStack result = selected.get().value().assemble(input, level.registryAccess());
        if (result.isEmpty()) return null;
        ItemStack catalyst = plan.catalyst().toStack();
        if (!PackagedOutputMatching.matches(pattern, result, result.getCount() * crafts) &&
                (crafts != 1 || !PackagedOutputMatching.matches(pattern, ObjectList.of(result, catalyst))))
            return null;

        var portion = new CompoundTag();
        portion.put("item", plan.material().toStack().save(level.registryAccess()));
        portion.putLong("count", plan.required() * crafts);
        var encoded = new ListTag();
        encoded.add(portion);
        var progress = new CompoundTag();
        progress.put("inputs", encoded);
        progress.put("catalyst", catalyst.save(level.registryAccess()));
        progress.put("result", result.save(level.registryAccess()));
        progress.putInt("required", plan.required());
        progress.putLong("crafts", crafts);
        return progress;
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var tile = machine(operation.level(), operation.position());
        if (tile == null) return false;
        var progress = operation.progress();
        var inventory = tile.getInventory();
        ItemStack catalyst = ItemStack.parse(operation.level().registryAccess(), progress.getCompound("catalyst")).orElseThrow();
        if (!progress.getBoolean("catalystDelivered")) {
            if (!empty(tile)) return false;
            if (operation.available(AEItemKey.of(catalyst)).signum() <= 0)
                throw new IllegalStateException("Quantum compressor catalyst is no longer owned by this operation");
            // The native handler rejects automation in slot 2; this is the same slot write as the native menu.
            inventory.setStackInSlot(2, catalyst.copy());
            operation.delivered(AEItemKey.of(catalyst), 1);
            progress.putBoolean("catalystDelivered", true);
            operation.changed();
        }
        if (!ItemStack.matches(catalyst, inventory.getStackInSlot(2)))
            throw new IllegalStateException("Extended Crafting compressor catalyst changed");
        if (tile.isEjecting()) throw new IllegalStateException("Extended Crafting compressor switched to eject mode");
        ItemStack result = ItemStack.parse(operation.level().registryAccess(), progress.getCompound("result")).orElseThrow();
        long crafts = progress.getLong("crafts");
        if (crafts == 0) crafts = 1; // Operations saved before reusable batching represent one craft.
        long produced = progress.getLong("produced");
        ItemStack output = inventory.getStackInSlot(0).copy();
        if (!output.isEmpty()) {
            int perCraft = result.getCount();
            long completed = output.getCount() / perCraft;
            if (output.getCount() % perCraft != 0 || completed > crafts - produced ||
                    !PackagedOutputMatching.sameKey(operation, result, output))
                throw new IllegalStateException("Unexpected Extended Crafting compression result");
            if (produced + completed == crafts &&
                    (progress.getLong("delivered") != progress.getInt("required") * crafts || tile.getMaterialCount() != 0 ||
                            !inventory.getStackInSlot(1).isEmpty()))
                throw new IllegalStateException("Extended Crafting compression finished with remaining materials");
            ItemStack extracted = inventory.extractItem(0, output.getCount(), false);
            if (!ItemStack.matches(extracted, output))
                throw new IllegalStateException("Compressor output extraction changed");
            operation.returned(AEItemKey.of(extracted), extracted.getCount());
            progress.putLong("produced", produced + completed);
            if (produced + completed == crafts) {
                inventory.setStackInSlot(2, ItemStack.EMPTY);
                operation.returned(AEItemKey.of(catalyst), 1);
                operation.complete();
            } else {
                operation.changed();
            }
            return true;
        }
        var encoded = progress.getList("inputs", Tag.TAG_COMPOUND);
        int index = progress.getInt("index");
        if (index >= encoded.size()) return false;
        var portion = encoded.getCompound(index);
        ItemStack input = ItemStack.parse(operation.level().registryAccess(), portion.getCompound("item")).orElseThrow();
        long remaining = portion.getLong("count");
        boolean unlimited = !tile.isLimitingInput();
        if (unlimited && !inventory.getStackInSlot(1).isEmpty()) return false;
        int amount = unlimited ? Math.toIntExact(remaining) : (int) Math.min(remaining, input.getMaxStackSize());
        if (amount <= 0) throw new IllegalArgumentException("Invalid quantum compressor input count");
        AEItemKey key = AEItemKey.of(input);
        if (operation.available(key).compareTo(BigInteger.valueOf(amount)) < 0)
            throw new IllegalStateException("Quantum compressor plan exceeds remaining owned materials");
        int accepted;
        if (unlimited) {
            ((QuantumCompressionBuffer) tile).dataEnergistics$bufferMaterial(input, amount);
            var journal = PackagedRecoveryJournal.get(operation.level());
            var evidence = journal.read(operation.id());
            evidence.putBoolean("compressor_batch", true);
            journal.write(operation.id(), evidence);
            accepted = amount;
        } else {
            accepted = amount - inventory.insertItem(1, input.copyWithCount(amount), false).getCount();
        }
        if (accepted == 0) return false;
        operation.delivered(key, accepted);
        portion.putLong("count", remaining - accepted);
        progress.putLong("delivered", progress.getLong("delivered") + accepted);
        if (remaining == accepted) progress.putInt("index", index + 1);
        operation.changed();
        return true;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        var level = operation.level();
        if (!level.isLoaded(operation.position())) return false;
        var journal = PackagedRecoveryJournal.get(level);
        var evidence = journal.read(operation.id());
        if (!evidence.getBoolean("compressor_batch")) return true;
        if (evidence.contains("compressor_assets", Tag.TAG_LIST)) {
            for (var encoded : evidence.getList("compressor_assets", Tag.TAG_COMPOUND)) {
                var stack = GenericStack.readTag(level.registryAccess(), (CompoundTag) encoded);
                if (stack == null || stack.amount() <= 0)
                    throw new IllegalStateException("Invalid packaged compressor recovery asset");
            }
            for (var encoded : evidence.getList("compressor_assets", Tag.TAG_COMPOUND)) {
                var stack = GenericStack.readTag(level.registryAccess(), (CompoundTag) encoded);
                operation.returned(stack.what(), stack.amount());
            }
        } else if (operation.id().equals(PackagedMachineClaims.get(level).owner(operation.position())) &&
                level.getBlockEntity(operation.position()) instanceof QuantumCompressionBuffer buffer) {
                    for (var stack : buffer.dataEnergistics$drainOperation()) {
                        operation.returned(stack.what(), stack.amount());
                    }
                }
        journal.release(operation.id());
        return true;
    }

    private static boolean empty(CompressorTileEntity tile) {
        if (tile.getMaterialCount() != 0 || tile.getProgress() != 0 || tile.isEjecting()) return false;
        for (int slot = 0; slot < tile.getInventory().getSlots(); slot++)
            if (!tile.getInventory().getStackInSlot(slot).isEmpty()) return false;
        return true;
    }

    private static @Nullable CompressorTileEntity machine(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof CompressorTileEntity tile ? tile : null;
    }
}
