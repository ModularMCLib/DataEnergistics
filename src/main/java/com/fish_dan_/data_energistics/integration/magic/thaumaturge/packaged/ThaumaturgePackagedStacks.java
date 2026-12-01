package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@NullMarked
final class ThaumaturgePackagedStacks {

    static final int PATTERN_SLOTS = 27;

    private ThaumaturgePackagedStacks() {}

    static @Nullable ItemStack withEssentia(ItemStack pattern, AspectList recipeCost) {
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (processing == null) return null;
        for (var stack : processing.sparseInputs()) {
            if (stack != null && ThaumaturgeEssentiaKeys.aspectOf(stack.what()) != null) return pattern;
        }
        var additions = new KeyCounter();
        for (var entry : recipeCost.entries()) {
            var key = ThaumaturgeEssentiaKeys.of(entry.aspect());
            if (key == null) return null;
            additions.add(key, entry.amount());
        }
        return withInputs(pattern, processing, additions);
    }

    static @Nullable ItemStack withInputs(ItemStack pattern, EncodedProcessingPattern processing, KeyCounter additions) {
        if (additions.isEmpty()) return pattern;
        var inputs = new ObjectArrayList<@Nullable GenericStack>(processing.sparseInputs());
        int slot = 0;
        for (var addition : additions) {
            while (slot < inputs.size() && inputs.get(slot) != null) slot++;
            if (slot >= PATTERN_SLOTS) return null;
            var stack = new GenericStack(addition.getKey(), addition.getLongValue());
            if (slot < inputs.size()) inputs.set(slot, stack);
            else inputs.add(stack);
            slot++;
        }
        var result = pattern.copy();
        result.set(AEComponents.ENCODED_PROCESSING_PATTERN, new EncodedProcessingPattern(inputs, processing.sparseOutputs()));
        return result;
    }

    static @Nullable Ingredients split(ServerLevel level, KeyCounter[] inputs, @Nullable AspectList allowedEssentia) {
        var items = new KeyCounter();
        var essentia = new KeyCounter();
        for (var counter : inputs) {
            for (var entry : counter) {
                var key = entry.getKey();
                long count = entry.getLongValue();
                if (count <= 0 || count > Integer.MAX_VALUE) return null;
                if (key instanceof AEItemKey) {
                    items.add(key, count);
                } else {
                    var id = ThaumaturgeEssentiaKeys.aspectOf(key);
                    var aspect = id == null ? null : Aspects.resolve(level, id);
                    long combined = essentia.get(key) + count;
                    if (aspect == null || combined > Integer.MAX_VALUE || allowedEssentia != null && combined > allowedEssentia.amountOf(aspect)) return null;
                    essentia.add(key, count);
                }
            }
        }
        return new Ingredients(items, essentia);
    }

    static @Nullable ItemStack singleCatalyst(KeyCounter items, Ingredient ingredient) {
        if (items.size() != 1) return null;
        var entry = items.iterator().next();
        var stack = ((AEItemKey) entry.getKey()).toStack();
        return entry.getLongValue() == 1 && ingredient.test(stack) ? stack : null;
    }

    static CompoundTag save(ServerLevel level, List<ItemStack> items, KeyCounter essentia, ItemStack expected) {
        var progress = new CompoundTag();
        var stacks = new ListTag();
        for (var item : items) stacks.add(item.saveOptional(level.registryAccess()));
        progress.put("items", stacks);
        var aspects = new ListTag();
        for (var entry : essentia) aspects.add(GenericStack.writeTag(level.registryAccess(), new GenericStack(entry.getKey(), entry.getLongValue())));
        progress.put("essentia", aspects);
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

    static void returnUnusedEssentia(PackagedMachineOperation operation) {
        transferEssentia(operation, null);
    }

    static void fundEssentia(PackagedMachineOperation operation, CompoundTag balance) {
        transferEssentia(operation, balance);
    }

    private static void transferEssentia(PackagedMachineOperation operation, @Nullable CompoundTag balance) {
        var tags = operation.progress().getList("essentia", Tag.TAG_COMPOUND);
        for (int i = 0; i < tags.size(); i++) {
            var stack = GenericStack.readTag(operation.level().registryAccess(), tags.getCompound(i));
            var aspect = stack == null ? null : ThaumaturgeEssentiaKeys.aspectOf(stack.what());
            if (aspect == null || stack.amount() <= 0) {
                throw new IllegalArgumentException("Invalid packaged Thaumaturge essentia");
            }
            long unused = operation.available(stack.what()).longValueExact();
            if (unused > 0) {
                operation.delivered(stack.what(), unused);
                if (balance == null) operation.returned(stack.what(), unused);
                else balance.putInt(aspect.location().toString(), Math.toIntExact(unused));
            }
        }
    }

    static void returned(PackagedMachineOperation operation, ItemStack stack) {
        if (!stack.isEmpty()) operation.returned(AEItemKey.of(stack), stack.getCount());
    }

    static void returnEssentia(PackagedMachineOperation operation, CompoundTag balance) {
        for (String id : balance.getAllKeys()) {
            int amount = balance.getInt(id);
            if (amount > 0) {
                var aspect = ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.parse(id));
                operation.returned(ThaumaturgeEssentiaKeys.of(aspect), amount);
            }
        }
    }

    record Ingredients(KeyCounter items, KeyCounter essentia) {}
}
