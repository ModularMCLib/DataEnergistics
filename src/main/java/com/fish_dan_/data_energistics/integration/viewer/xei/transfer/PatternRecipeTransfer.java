package com.fish_dan_.data_energistics.integration.viewer.xei.transfer;

import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter.OrderedRecipe;
import com.fish_dan_.data_energistics.client.terminal.encoding.TerminalViewerRecipeTransfer;

import appeng.api.stacks.GenericStack;
import appeng.core.network.serverbound.InventoryActionPacket;
import appeng.helpers.InventoryAction;
import appeng.integration.modules.itemlists.EncodingHelper;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.menu.slot.FakeSlot;
import appeng.parts.encoding.EncodingMode;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Invokes recipe hooks at the shared JEI and EMI transfer boundaries. */
@NullMarked
public final class PatternRecipeTransfer {

    private static final ObjectList<PatternRecipeTransferAdapter> ADAPTERS = new ObjectArrayList<>();

    private PatternRecipeTransfer() {}

    public static void register(PatternRecipeTransferAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    public static @Nullable ResourceLocation recipeId(Object recipe, @Nullable RegistryAccess registries) {
        for (var adapter : ADAPTERS) {
            var id = adapter.recipeId(recipe, registries);
            if (id != null) return id;
        }
        return null;
    }

    public static @Nullable ObjectList<List<GenericStack>> itemInputs(Object recipe) {
        var inputs = registeredInputs(recipe);
        return inputs == null ? null : new ObjectArrayList<>(inputs);
    }

    private static @Nullable ObjectList<ObjectList<GenericStack>> registeredInputs(Object recipe) {
        recipe = unwrap(recipe);
        for (var adapter : ADAPTERS) {
            var inputs = adapter.itemInputs(recipe);
            if (inputs != null) return inputs;
        }
        return null;
    }

    public static @Nullable ObjectList<@Nullable GenericStack> selectInputs(AbstractContainerMenu menu, Object recipe) {
        var inputs = registeredInputs(recipe);
        if (inputs == null) return null;
        var selected = new ObjectArrayList<@Nullable GenericStack>(inputs.size());
        for (var alternatives : inputs) selected.add(TerminalViewerRecipeTransfer.choose(menu, alternatives, -1));
        return selected;
    }

    public static boolean encode(PatternEncodingTermMenu menu, Object recipe, List<List<GenericStack>> inputs) {
        var ordered = orderedRecipe(recipe);
        if (ordered != null) {
            var inputSlots = menu.getProcessingInputSlots();
            var outputSlots = menu.getProcessingOutputSlots();
            if (ordered.inputs().size() > inputSlots.length || ordered.outputs().size() > outputSlots.length)
                throw new IllegalArgumentException("Ordered recipe does not fit the processing editor: " + recipe);
            menu.setMode(EncodingMode.PROCESSING);
            setSlots(inputSlots, ordered.inputs());
            setSlots(outputSlots, ordered.outputs());
            return true;
        }
        var output = output(recipe, menu.getPlayer().registryAccess());
        if (output == null) return false;
        EncodingHelper.encodeProcessingRecipe(menu, inputs, ObjectList.of(output));
        return true;
    }

    public static @Nullable OrderedRecipe orderedRecipe(Object recipe) {
        recipe = unwrap(recipe);
        for (var adapter : ADAPTERS) {
            var ordered = adapter.orderedRecipe(recipe);
            if (ordered != null) return ordered;
        }
        return null;
    }

    public static @Nullable GenericStack output(Object recipe, RegistryAccess registries) {
        recipe = unwrap(recipe);
        for (var adapter : ADAPTERS) {
            var output = adapter.output(recipe, registries);
            if (output != null) return output;
        }
        return null;
    }

    private static Object unwrap(Object recipe) {
        return recipe instanceof RecipeHolder<?> holder ? holder.value() : recipe;
    }

    private static void setSlots(FakeSlot[] slots, ObjectList<GenericStack> stacks) {
        for (int slot = 0; slot < slots.length; slot++) {
            var stack = slot < stacks.size() ? GenericStack.wrapInItemStack(stacks.get(slot)) : ItemStack.EMPTY;
            PacketDistributor.sendToServer(new InventoryActionPacket(InventoryAction.SET_FILTER, slots[slot].index, stack));
        }
    }
}
