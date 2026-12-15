package com.fish_dan_.data_energistics.client.terminal.encoding;

import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.common.terminal.player.encoding.TerminalPatternContext;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalMachineRecipe;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalWorkspace;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.PatternProviderViewerWorkstations;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.slot.FakeSlot;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Both viewers transfer ingredients and identity together; catalyst roles are never treated as inputs. */
@NullMarked
public final class TerminalViewerRecipeTransfer {

    private TerminalViewerRecipeTransfer() {}

    public static @Nullable GenericStack choose(AbstractContainerMenu menu, ObjectList<GenericStack> alternatives, long amount) {
        return choose(menu, alternatives, amount, false);
    }

    public static @Nullable GenericStack chooseCapabilityInput(AbstractContainerMenu menu, List<GenericStack> alternatives) {
        return choose(menu, alternatives, -1, true);
    }

    private static @Nullable GenericStack choose(AbstractContainerMenu menu, List<GenericStack> alternatives, long amount, boolean genericAvailability) {
        GenericStack selected = null;
        long best = -1;
        for (var stack : alternatives) {
            long rank = genericAvailability || stack.what() instanceof AEItemKey ? TerminalOverlayClient.ingredientRank(menu, stack.what()) : 0;
            if (rank > best) {
                selected = new GenericStack(stack.what(), amount > 0 ? amount : stack.amount());
                best = rank;
            }
        }
        return selected;
    }

    public static @Nullable CapabilityRecipe capabilityRecipe(AbstractContainerMenu menu, @Nullable ResourceLocation id, ResourceLocation category) {
        var pos = TerminalOverlayClient.recipeMachinePosition(menu);
        var level = Minecraft.getInstance().level;
        if (id == null || pos == null || level == null) return null;
        var recipe = level.getRecipeManager().byKey(id).orElse(null);
        if (recipe == null || !TerminalMachineRecipe.isMachine(recipe.value())) return null;
        var state = level.getBlockState(pos);
        var item = state.getBlock().asItem();
        if (!TerminalMachineRecipe.usesMachine(recipe.value(), state, () -> item != Items.AIR &&
                PatternProviderViewerWorkstations.resolve(category).contains(BuiltInRegistries.ITEM.getKey(item))))
            return null;
        return new CapabilityRecipe(id, BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** A viewer identifies the workstation, while the server owns the bound position and resolves all six faces. */
    public record CapabilityRecipe(ResourceLocation id, ResourceLocation workstation) {

        public CompoundTag request(ObjectList<GenericStack> inputs) {
            var data = new CompoundTag();
            data.putString("recipe", id.toString());
            data.putString("workstation", workstation.toString());
            data.putBoolean("capability", true);
            var entries = new ListTag();
            var registries = Minecraft.getInstance().player.registryAccess();
            for (var input : inputs) entries.add(GenericStack.writeTag(registries, input));
            data.put("capability_inputs", entries);
            return data;
        }
    }

    /** The viewer's own handler supplies slot order; only physical item inputs are eligible for network refill. */
    public static @Nullable CompoundTag hostTargets(AbstractContainerMenu menu, @Nullable Recipe<?> recipe,
                                                    ObjectList<@Nullable Slot> slots, ObjectList<@Nullable GenericStack> inputs) {
        if (slots.isEmpty() || inputs.size() > slots.size()) return null;
        var player = Minecraft.getInstance().player;
        ListTag targets = new ListTag();
        for (int index = 0; index < slots.size(); index++) {
            int source = index;
            if (slots.size() == 9 && inputs.size() != 9 && recipe instanceof ShapedRecipe shaped) {
                int row = index / 3;
                int column = index % 3;
                source = row < shaped.getHeight() && column < shaped.getWidth() ? row * shaped.getWidth() + column : -1;
            }
            GenericStack input = source >= 0 && source < inputs.size() ? inputs.get(source) : null;
            Slot slot = slots.get(index);
            if (slot == null) {
                if (input != null) return null;
                continue;
            }
            if (slot.index < 0 || slot.index >= menu.slots.size() || menu.getSlot(slot.index) != slot ||
                    slot.container == player.getInventory() || slot instanceof FakeSlot || slot instanceof ResultSlot || !slot.isActive())
                return null;
            if (input != null && (!(input.what() instanceof AEItemKey key) || !slot.mayPlace(key.toStack(1)))) return null;
            CompoundTag target = new CompoundTag();
            target.putInt("slot", slot.index);
            target.put("stack", GenericStack.writeTag(player.registryAccess(), input));
            targets.add(target);
        }
        if (targets.isEmpty()) return null;
        CompoundTag data = new CompoundTag();
        data.put("targets", targets);
        return data;
    }

    /** Machine positions come from the viewer's registered handler, in the order of the displayed inputs. */
    public static @Nullable CompoundTag machineTargets(AbstractContainerMenu menu, RecipeHolder<?> recipe,
                                                       ObjectList<@Nullable Slot> slots, ObjectList<ObjectList<GenericStack>> inputs) {
        if (slots.isEmpty() || slots.size() > 256) return null;
        var first = slots.getFirst();
        if (first == null) return null;
        var container = first.container;
        var player = Minecraft.getInstance().player;
        if (container == player.getInventory()) return null;
        var ingredients = TerminalMachineRecipe.mappedInputs(recipe.value(), container, slots.size());
        if (ingredients == null) return null;
        boolean grid = container instanceof CraftingContainer;
        // Viewers may pad a smaller recipe or omit blank cells. Only the native recipe determines the gaps.
        var displayed = grid ? inputs.stream().filter(options -> !options.isEmpty()).toList() : inputs;
        int source = 0;
        ListTag targets = new ListTag();
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            if (slot == null || slot.index < 0 || slot.index >= menu.slots.size() || menu.getSlot(slot.index) != slot ||
                    slot.container != container || slot instanceof FakeSlot || slot instanceof ResultSlot ||
                    !slot.isActive() || grid && slot.getContainerSlot() != index)
                return null;
            var existing = slot.getItem();
            var ingredient = ingredients.get(index);
            CompoundTag target = new CompoundTag();
            target.putInt("slot", slot.index);
            targets.add(target);
            if (grid && ingredient.isEmpty()) {
                if (!existing.isEmpty()) return null;
                continue;
            }
            if (source >= displayed.size()) return null;
            var allowed = new ObjectArrayList<GenericStack>();
            for (var option : displayed.get(source++)) {
                if (option.what() instanceof AEItemKey key && TerminalMachineRecipe.accepts(ingredient, key, option.amount()) &&
                        (existing.isEmpty() || key.matches(existing)) && slot.mayPlace(key.toStack((int) option.amount())) &&
                        option.amount() <= slot.getMaxStackSize(key.toStack(1)))
                    allowed.add(option);
            }
            var input = choose(menu, allowed, -1);
            if (input == null) return null;
            target.put("stack", GenericStack.writeTag(player.registryAccess(), input));
        }
        if (source == 0 || source != displayed.size()) return null;
        CompoundTag data = new CompoundTag();
        data.putString("recipe", recipe.id().toString());
        data.put("targets", targets);
        return data;
    }

    public static @Nullable CompoundTag prepare(AbstractContainerMenu menu,
                                                @Nullable Recipe<?> recipe,
                                                ObjectList<? extends @Nullable GenericStack> inputs,
                                                ObjectList<? extends @Nullable GenericStack> outputs,
                                                boolean preserveSlots,
                                                ResourceLocation type, @Nullable ResourceLocation recipeId) {
        if (TerminalOverlayClient.encodingWorkspace(menu) == null) return null;
        TerminalWorkspace workspace = recipe != null && recipe.getType() == RecipeType.CRAFTING ? TerminalWorkspace.CRAFTING :
                recipe != null && recipe.getType() == RecipeType.SMITHING ? TerminalWorkspace.SMITHING :
                        recipe != null && recipe.getType() == RecipeType.STONECUTTING ? TerminalWorkspace.STONECUTTING : TerminalWorkspace.PROCESSING;
        boolean merge = workspace == TerminalWorkspace.PROCESSING && !preserveSlots;
        var patternInputs = merge ? mergeProcessingStacks(inputs) : inputs;
        var patternOutputs = merge ? mergeProcessingStacks(outputs) : outputs;
        if (patternInputs.size() > workspace.patternInputSlots() || patternOutputs.size() > workspace.patternOutputSlots()) return null;
        var registries = Minecraft.getInstance().level.registryAccess();
        ListTag inputData = new ListTag();
        for (int index = 0; index < workspace.patternInputSlots(); index++) {
            int source = index;
            if (workspace == TerminalWorkspace.CRAFTING && recipe instanceof ShapedRecipe shaped && patternInputs.size() != 9) {
                int row = index / 3;
                int column = index % 3;
                source = row < shaped.getHeight() && column < shaped.getWidth() ? row * shaped.getWidth() + column : -1;
            }
            inputData.add(GenericStack.writeTag(registries, source >= 0 && source < patternInputs.size() ? patternInputs.get(source) : null));
        }
        ListTag outputData = new ListTag();
        for (int index = 0; index < workspace.patternOutputSlots(); index++)
            outputData.add(GenericStack.writeTag(registries, index < patternOutputs.size() ? patternOutputs.get(index) : null));
        CompoundTag data = new CompoundTag();
        data.putString("workspace", workspace.id());
        data.put("inputs", inputData);
        data.put("outputs", outputData);
        data.put("context", new TerminalPatternContext(type, recipeId).save());
        return data;
    }

    private static ObjectList<GenericStack> mergeProcessingStacks(ObjectList<? extends @Nullable GenericStack> stacks) {
        ObjectList<GenericStack> merged = new ObjectArrayList<>();
        for (var stack : stacks) {
            if (stack == null) continue;
            for (int index = 0; index < merged.size(); index++) {
                var previous = merged.get(index);
                if (!previous.what().equals(stack.what())) continue;
                long amount = Math.min(stack.amount(), Long.MAX_VALUE - previous.amount());
                merged.set(index, new GenericStack(previous.what(), previous.amount() + amount));
                // Match AE's transfer behavior: keep any amount exceeding one long in a separate entry.
                stack = amount < stack.amount() ? new GenericStack(stack.what(), stack.amount() - amount) : null;
                break;
            }
            if (stack != null) merged.add(stack);
        }
        return merged;
    }
}
