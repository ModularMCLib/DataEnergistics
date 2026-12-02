package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeVisKey;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

@NullMarked
final class ThaumaturgePackagedStacks {

    private ThaumaturgePackagedStacks() {}

    static @Nullable EncodedProcessingPattern withoutSupplyResources(EncodedProcessingPattern processing) {
        var inputs = withoutSupplyResources(processing.sparseInputs());
        var outputs = withoutSupplyResources(processing.sparseOutputs());
        if (inputs == processing.sparseInputs() && outputs == processing.sparseOutputs()) return processing;
        if (inputs.stream().allMatch(Objects::isNull) || outputs.stream().allMatch(Objects::isNull)) return null;
        return new EncodedProcessingPattern(inputs, outputs);
    }

    private static List<@Nullable GenericStack> withoutSupplyResources(List<@Nullable GenericStack> stacks) {
        ObjectArrayList<@Nullable GenericStack> filtered = null;
        for (int slot = 0; slot < stacks.size(); slot++) {
            var stack = stacks.get(slot);
            if (stack == null || !(stack.what() instanceof ThaumaturgeVisKey || ThaumaturgeEssentiaKeys.isEssentia(stack.what()))) continue;
            if (filtered == null) filtered = new ObjectArrayList<>(stacks);
            filtered.set(slot, null);
        }
        return filtered == null ? stacks : filtered;
    }

    static ItemStack withProcessing(ItemStack pattern, EncodedProcessingPattern processing) {
        if (pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN) == processing) return pattern;
        var result = pattern.copy();
        result.set(AEComponents.ENCODED_PROCESSING_PATTERN, processing);
        return result;
    }

    static @Nullable KeyCounter itemInputs(KeyCounter[] inputs) {
        var items = new KeyCounter();
        for (var counter : inputs) {
            for (var entry : counter) {
                var key = entry.getKey();
                long count = entry.getLongValue();
                if (!(key instanceof AEItemKey) || count <= 0 || count > Integer.MAX_VALUE) return null;
                items.add(key, count);
            }
        }
        return items;
    }

    static @Nullable ItemStack singleCatalyst(KeyCounter items, Ingredient ingredient) {
        if (items.size() != 1) return null;
        var entry = items.iterator().next();
        var stack = ((AEItemKey) entry.getKey()).toStack();
        return entry.getLongValue() == 1 && ingredient.test(stack) ? stack : null;
    }

    static CompoundTag save(ServerLevel level, List<ItemStack> items, ItemStack expected) {
        var progress = new CompoundTag();
        var stacks = new ListTag();
        for (var item : items) stacks.add(item.saveOptional(level.registryAccess()));
        progress.put("items", stacks);
        progress.put("expected", expected.save(level.registryAccess()));
        return progress;
    }

    static ObjectList<ItemStack> items(PackagedMachineOperation operation) {
        var tags = operation.progress().getList("items", Tag.TAG_COMPOUND);
        var stacks = new ObjectArrayList<ItemStack>(tags.size());
        for (int i = 0; i < tags.size(); i++) {
            stacks.add(ItemStack.parseOptional(operation.level().registryAccess(), tags.getCompound(i)));
        }
        return stacks;
    }

    static ItemStack expected(PackagedMachineOperation operation) {
        return ItemStack.parse(operation.level().registryAccess(), operation.progress().getCompound("expected")).orElseThrow();
    }

    static void returned(PackagedMachineOperation operation, ItemStack stack) {
        if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
    }
}
