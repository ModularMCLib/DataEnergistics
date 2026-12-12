package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedRecipeCatalog;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalIngredientSupply.Target;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalViewerTransfer.Machine;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.helpers.ICraftingGridMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Some viewers own a multi-block transfer and only read the player's inventory. The existing processing
 * pattern lookup validates the complete recipe and live structure without starting it. Only the registered
 * viewer handler may then distribute the items. No machine slot or adjacent inventory is inferred here.
 */
@NullMarked
record TerminalHandlerSupply(long sequence, PackagedMachineAdapter adapter, IPatternDetails pattern, KeyCounter[] inputs) {

    static @Nullable Machine resolve(ServerPlayer player, BlockEntity machine, RecipeHolder<?> recipe, ListTag entries, long sequence) {
        if (entries.isEmpty() || entries.size() > AEProcessingPattern.MAX_INPUT_SLOTS) return null;
        var level = player.serverLevel();
        var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
        if (type == null) return null;
        var output = GenericStack.fromItemStack(recipe.value().getResultItem(player.registryAccess()));
        if (output == null) return null;
        var stacks = new ObjectArrayList<GenericStack>(entries.size());
        var supplied = new KeyCounter();
        var demand = new Object2IntLinkedOpenHashMap<AEItemKey>();
        for (int i = 0; i < entries.size(); i++) {
            var stack = GenericStack.readTag(player.registryAccess(), entries.getCompound(i));
            if (stack == null || !(stack.what() instanceof AEItemKey key) || AEItems.MISSING_CONTENT.is(key) ||
                    stack.amount() <= 0 || stack.amount() > key.getMaxStackSize())
                return null;
            stacks.add(stack);
            supplied.add(key, stack.amount());
            demand.addTo(key, (int) stack.amount());
        }
        for (var adapter : PackagedRecipeCatalog.registered().forType(type)) {
            if (!adapter.supportsRecipe(level, machine.getBlockPos(), type, recipe.id())) continue;
            var encoded = PatternDetailsHelper.encodeProcessingPattern(stacks, ObjectList.of(output));
            var completed = adapter.completeEncoding(level, recipe.id(), encoded);
            if (completed == null) return null;
            var pattern = PatternDetailsHelper.decodePattern(completed, level);
            if (pattern == null) return null;
            var supply = new TerminalHandlerSupply(sequence, adapter, pattern, new KeyCounter[] { supplied });
            return new Machine(player.containerMenu, machine, recipe, destinations(player, demand), null, supply);
        }
        return null;
    }

    boolean accepts(ServerLevel level, BlockPos pos, ResourceLocation recipe) {
        for (var face : Direction.values()) {
            if (adapter.prepare(level, pos, face, recipe, pattern, inputs) != null) return true;
        }
        return false;
    }

    private static ObjectList<Target> destinations(ServerPlayer player, Object2IntLinkedOpenHashMap<AEItemKey> demand) {
        var menu = player.containerMenu;
        var inventory = player.getInventory();
        var seen = new IntOpenHashSet();
        var occupied = new Object2ObjectLinkedOpenHashMap<Slot, AEItemKey>();
        var empty = new ObjectArrayList<Slot>();
        for (var slot : menu.slots) {
            if (slot.container != inventory && !(slot instanceof SlotItemHandler wrapped &&
                    wrapped.getItemHandler() instanceof InvWrapper inv && inv.getInv() == inventory))
                continue;
            int index = slot.getContainerSlot();
            if (index < 0 || index >= inventory.items.size() || !slot.isActive() || !seen.add(index) ||
                    menu instanceof ICraftingGridMenu grid && grid.isPlayerInventorySlotLocked(index))
                continue;
            var stack = slot.getItem();
            var key = AEItemKey.of(stack);
            if (key == null) {
                empty.add(slot);
            } else if (demand.getInt(key) > 0 && slot.mayPickup(player)) {
                demand.addTo(key, -stack.getCount());
                occupied.put(slot, key);
            }
        }

        // Retain already-owned inputs in the refill snapshot. Only the shortage is withdrawn from ME.
        var targets = new ObjectArrayList<Target>();
        for (var entry : occupied.object2ObjectEntrySet()) {
            var slot = entry.getKey();
            var stack = slot.getItem();
            var key = entry.getValue();
            int amount = stack.getCount();
            int missing = demand.getInt(key);
            if (missing > 0 && slot.mayPlace(stack)) {
                int extra = Math.clamp(Math.min(stack.getMaxStackSize(), slot.getMaxStackSize(stack)) - amount, 0, missing);
                amount += extra;
                demand.addTo(key, -extra);
            }
            targets.add(new Target(slot, key, amount));
        }
        for (var entry : demand.object2IntEntrySet()) {
            var key = entry.getKey();
            int missing = entry.getIntValue();
            if (missing <= 0) continue;
            var sample = key.toStack(1);
            for (var it = empty.iterator(); missing > 0 && it.hasNext();) {
                var slot = it.next();
                if (!slot.mayPlace(sample)) continue;
                int amount = Math.min(missing, Math.min(key.getMaxStackSize(), slot.getMaxStackSize(sample)));
                if (amount <= 0) continue;
                targets.add(new Target(slot, key, amount));
                missing -= amount;
                it.remove();
            }
            if (missing > 0) return ObjectList.of();
        }
        return new ObjectImmutableList<>(targets);
    }
}
