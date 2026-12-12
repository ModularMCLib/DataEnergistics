package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalConnection;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import appeng.menu.slot.FakeSlot;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Resolves viewer-declared input positions against the server's current host menu and slot rules. */
@NullMarked
public final class TerminalViewerTransfer {

    private TerminalViewerTransfer() {}

    public static ObjectList<TerminalIngredientSupply.Target> targets(ServerPlayer player, CompoundTag data) {
        var entries = data.getList("targets", Tag.TAG_COMPOUND);
        if (entries.isEmpty() || entries.size() > 256) throw new IllegalArgumentException("Invalid terminal recipe target count");
        var result = new ObjectArrayList<TerminalIngredientSupply.Target>();
        var seen = new IntOpenHashSet();
        for (Tag entry : entries) {
            CompoundTag tag = (CompoundTag) entry;
            int index = tag.getInt("slot");
            if (index < 0 || index >= player.containerMenu.slots.size() || !seen.add(index))
                throw new IllegalArgumentException("Invalid terminal recipe target slot");
            var slot = player.containerMenu.getSlot(index);
            if (slot.container == player.getInventory() || slot instanceof FakeSlot || slot instanceof ResultSlot)
                throw new IllegalArgumentException("Terminal recipe target is not a host input");
            GenericStack stack = GenericStack.readTag(player.registryAccess(), tag.getCompound("stack"));
            if (stack == null) {
                if (slot.hasItem() && !slot.mayPlace(slot.getItem())) throw new IllegalArgumentException("Cannot clear a result slot");
                result.add(new TerminalIngredientSupply.Target(slot, null, 0));
            } else {
                if (!(stack.what() instanceof AEItemKey key) || stack.amount() <= 0 || stack.amount() > Integer.MAX_VALUE)
                    throw new IllegalArgumentException("Invalid physical recipe ingredient");
                result.add(new TerminalIngredientSupply.Target(slot, key, (int) stack.amount()));
            }
        }
        return result;
    }

    public static @Nullable Machine machine(ServerPlayer player, CompoundTag data, long sequence) {
        ResourceLocation id = ResourceLocation.tryParse(data.getString("recipe"));
        if (id == null) return null;
        var recipe = player.serverLevel().getRecipeManager().byKey(id).orElse(null);
        if (recipe == null || !TerminalMachineRecipe.isMachine(recipe.value())) return null;
        AbstractContainerMenu menu = player.containerMenu;
        if (data.contains("handler_inputs")) {
            var machine = ((TerminalMachineMenu) menu).dataEnergistics$machine();
            if (machine == null || data.contains("targets") || data.contains("capability") || data.contains("capability_inputs")) return null;
            return TerminalHandlerSupply.resolve(player, machine, recipe, data.getList("handler_inputs", Tag.TAG_COMPOUND), sequence);
        }
        if (data.getBoolean("capability")) {
            if (data.contains("targets")) return null;
            var machine = ((TerminalMachineMenu) menu).dataEnergistics$machine();
            var entries = data.getList("capability_inputs", Tag.TAG_COMPOUND);
            if (machine == null || entries.isEmpty() || entries.size() > 256) return null;
            var state = machine.getBlockState();
            boolean viewerInputs = data.contains("workstation", Tag.TAG_STRING);
            if (viewerInputs && !BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(ResourceLocation.tryParse(data.getString("workstation"))))
                return null;
            if (!TerminalMachineRecipe.usesMachine(recipe.value(), state, () -> viewerInputs)) return null;
            var inputs = new ObjectArrayList<GenericStack>(entries.size());
            for (int index = 0; index < entries.size(); index++) {
                var input = GenericStack.readTag(player.registryAccess(), entries.getCompound(index));
                if (input == null || input.amount() <= 0 || AEItems.MISSING_CONTENT.is(input.what())) return null;
                inputs.add(input);
            }
            if (!TerminalCapabilityRecipes.accepts(player.serverLevel(), recipe, inputs, viewerInputs)) return null;
            return new Machine(menu, machine, recipe, ObjectList.of(), new TerminalCapabilityMachine(machine, inputs), null);
        }
        var targets = targets(player, data);
        var container = targets.getFirst().slot().container;
        boolean grid = container instanceof CraftingContainer;
        // A menu-backed grid is a wrapper, not the block entity that opened the server menu.
        var blockEntity = grid ? ((TerminalMachineMenu) menu).dataEnergistics$machine() :
                container instanceof BlockEntity owner ? owner : null;
        if (blockEntity == null) return null;
        var ingredients = TerminalMachineRecipe.mappedInputs(recipe.value(), container, targets.size());
        if (ingredients == null) return null;
        var physicalSlots = new IntOpenHashSet();
        boolean hasInput = false;
        for (int index = 0; index < targets.size(); index++) {
            var target = targets.get(index);
            var slot = target.slot();
            if (slot.container != container || (grid ? slot.getContainerSlot() != index : !physicalSlots.add(slot.getContainerSlot()))) return null;
            var ingredient = ingredients.get(index);
            if (grid && ingredient.isEmpty()) {
                if (target.key() != null) return null;
                continue;
            }
            if (target.key() == null || !TerminalMachineRecipe.accepts(ingredient, target.key(), target.amount())) return null;
            hasInput = true;
        }
        if (!hasInput) return null;
        return new Machine(menu, blockEntity, recipe, new ObjectImmutableList<>(targets), null, null);
    }

    /** Keeps the validated menu, its physical inventory and the recipe instance from this datapack reload. */
    public record Machine(AbstractContainerMenu menu, BlockEntity blockEntity, RecipeHolder<?> recipe,
                          ObjectList<TerminalIngredientSupply.Target> targets, @Nullable TerminalCapabilityMachine capability,
                          @Nullable TerminalHandlerSupply handler) {

        public boolean sameTarget(Machine other) {
            if (menu != other.menu || blockEntity != other.blockEntity || recipe != other.recipe) return false;
            if (capability != null || other.capability != null)
                return capability != null && other.capability != null && capability.inputs().equals(other.capability.inputs());
            return (handler == null) == (other.handler == null) && targets.equals(other.targets);
        }

        public boolean isCurrent(ServerPlayer player) {
            var level = player.serverLevel();
            var position = blockEntity.getBlockPos();
            return !blockEntity.isRemoved() && blockEntity.getLevel() == level && level.getChunkSource().hasChunk(position.getX() >> 4, position.getZ() >> 4) &&
                    level.getBlockEntity(position) == blockEntity && level.getRecipeManager().byKey(recipe.id()).orElse(null) == recipe &&
                    player.canInteractWithBlock(position, 0) && level.mayInteract(player, position) &&
                    (handler == null || handler.accepts(level, position, recipe.id()));
        }

        public boolean canSubmit(ServerPlayer player, TerminalConnection connection) {
            return !player.isSpectator() && menu.stillValid(player) && isCurrent(player) &&
                    (capability == null || !capability.resolve(player.serverLevel(), connection.source()).isEmpty());
        }

        public boolean usesCapability() {
            return capability != null;
        }

        public long handlerSequence() {
            return handler == null ? 0 : handler.sequence();
        }
    }
}
