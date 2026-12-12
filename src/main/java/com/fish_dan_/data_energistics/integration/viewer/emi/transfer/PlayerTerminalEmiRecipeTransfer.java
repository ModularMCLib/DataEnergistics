package com.fish_dan_.data_energistics.integration.viewer.emi.transfer;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.client.terminal.encoding.TerminalViewerRecipeTransfer;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalMachineRecipe;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.PatternRecipeTransfer;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.emi.EmiStackHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.common.util.TriState;

import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.screen.RecipeScreen;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Selects the overlay only while its encoder is visible; the host's ordinary recipe handlers keep ownership otherwise.
 */
@NullMarked
public final class PlayerTerminalEmiRecipeTransfer<T extends AbstractContainerMenu> implements EmiRecipeHandler<T> {

    private final @Nullable EmiRecipeHandler<T> host;

    public PlayerTerminalEmiRecipeTransfer(@Nullable EmiRecipeHandler<T> host) {
        this.host = host;
    }

    public static boolean recipeScreen(@Nullable Screen screen) {
        return screen instanceof RecipeScreen;
    }

    @Override
    public EmiPlayerInventory getInventory(AbstractContainerScreen<T> screen) {
        return host == null ? new EmiPlayerInventory(ObjectList.of()) : host.getInventory(screen);
    }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) {
        return host == null || host.supportsRecipe(recipe);
    }

    @Override
    public boolean alwaysDisplaySupport(EmiRecipe recipe) {
        return false;
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<T> context) {
        var result = supply(recipe, context, false);
        if (result != TriState.DEFAULT) return result == TriState.TRUE;
        return host != null && host.canCraft(recipe, context) || prepare(recipe, context) != null;
    }

    @Override
    public boolean craft(EmiRecipe recipe, EmiCraftContext<T> context) {
        var result = supply(recipe, context, true);
        if (result != TriState.DEFAULT) return result == TriState.TRUE;
        CompoundTag data = prepare(recipe, context);
        boolean transferred = host != null && host.canCraft(recipe, context) && host.craft(recipe, context);
        if (data != null) TerminalOverlayClient.transferRecipe(context.getScreenHandler(), data);
        return transferred || data != null;
    }

    private TriState supply(EmiRecipe recipe, EmiCraftContext<T> context, boolean submit) {
        var menu = context.getScreenHandler();
        if (!TerminalOverlayClient.canSupplyRecipe(menu)) return TriState.DEFAULT;
        if (host == null) {
            var targets = capabilityTargets(recipe, menu);
            if (targets == null) return TriState.DEFAULT;
            if (submit) TerminalOverlayClient.supplyRecipe(menu, targets);
            return TriState.TRUE;
        }
        if (host instanceof StandardRecipeHandler<T> standard)
            return supplySlots(recipe, context, new ObjectArrayList<>(standard.getCraftingSlots(recipe, menu)), submit);
        if (!MOD.JEI.isLoaded()) return TriState.DEFAULT;
        return JemiTerminalTransfer.offer(context, recipe, host, submit, slots -> supplySlots(recipe, context, slots, submit));
    }

    private TriState supplySlots(EmiRecipe recipe, EmiCraftContext<T> context, ObjectList<@Nullable Slot> slots, boolean submit) {
        var menu = context.getScreenHandler();
        var targets = hostTargets(recipe, menu, slots);
        if (targets == null) return TriState.DEFAULT;
        if (submit) {
            if (!targets.contains("recipe")) {
                CompoundTag data = prepare(recipe, context);
                if (data != null) TerminalOverlayClient.transferRecipe(menu, data);
            }
            TerminalOverlayClient.supplyRecipe(menu, targets);
        }
        return TriState.TRUE;
    }

    private ObjectList<@Nullable GenericStack> inputs(EmiRecipe recipe, T menu) {
        ObjectList<@Nullable GenericStack> inputs = new ObjectArrayList<>();
        for (EmiIngredient ingredient : recipe.getInputs()) {
            ObjectList<GenericStack> alternatives = new ObjectArrayList<>();
            for (var stack : ingredient.getEmiStacks()) {
                GenericStack value = EmiStackHelper.toGenericStack(stack);
                if (value != null) alternatives.add(value);
            }
            inputs.add(TerminalViewerRecipeTransfer.choose(menu, alternatives, ingredient.getAmount()));
        }
        return inputs;
    }

    private @Nullable CompoundTag hostTargets(EmiRecipe recipe, T menu, ObjectList<@Nullable Slot> slots) {
        var holder = recipe.getBackingRecipe();
        if (holder == null) {
            var category = recipe.getCategory();
            if (category == VanillaEmiRecipeCategories.CRAFTING || category == VanillaEmiRecipeCategories.SMITHING || category == VanillaEmiRecipeCategories.STONECUTTING)
                return TerminalViewerRecipeTransfer.hostTargets(menu, null, slots, inputs(recipe, menu));
            return null;
        }
        if (TerminalMachineRecipe.isMachine(holder.value())) {
            var inputs = new ObjectArrayList<ObjectList<GenericStack>>();
            for (var ingredient : recipe.getInputs()) {
                var alternatives = new ObjectArrayList<GenericStack>();
                if (ingredient.isEmpty()) {
                    inputs.add(alternatives);
                    continue;
                }
                for (var stack : ingredient.getEmiStacks()) {
                    var item = stack.getItemStack();
                    if (item.isEmpty()) return null;
                    var input = GenericStack.fromItemStack(item);
                    if (input != null) alternatives.add(new GenericStack(input.what(), ingredient.getAmount()));
                }
                inputs.add(alternatives);
            }
            return TerminalViewerRecipeTransfer.machineTargets(menu, holder, slots, inputs);
        }
        return TerminalViewerRecipeTransfer.hostTargets(menu, holder.value(), slots, inputs(recipe, menu));
    }

    private @Nullable CompoundTag capabilityTargets(EmiRecipe recipe, T menu) {
        var target = TerminalViewerRecipeTransfer.capabilityRecipe(menu, EmiPatternTransferContextBridge.resolveRecipeId(recipe.getBackingRecipe(), recipe),
                recipe.getCategory().getId());
        if (target == null) return null;
        var inputs = new ObjectArrayList<GenericStack>();
        // EMI can normalize each candidate to one and keep the required amount on the ingredient.
        for (var alternatives : EmiStackHelper.ofInputs(recipe)) {
            var input = TerminalViewerRecipeTransfer.chooseCapabilityInput(menu, alternatives);
            if (input == null) return target.request(ObjectList.of());
            inputs.add(input);
        }
        return target.request(inputs);
    }

    private @Nullable CompoundTag prepare(EmiRecipe recipe, EmiCraftContext<T> context) {
        var holder = recipe.getBackingRecipe();
        var menu = context.getScreenHandler();
        var view = EmiPatternTransferContextBridge.displayedRecipe(holder, recipe);
        var type = EmiPatternTransferContextBridge.resolve(recipe).recipeTypeId();
        var id = EmiPatternTransferContextBridge.resolveRecipeId(holder, recipe);
        var ordered = PatternRecipeTransfer.orderedRecipe(view);
        if (ordered != null)
            return TerminalViewerRecipeTransfer.prepare(menu, null, ordered.inputs(), ordered.outputs(), true, type, id);

        var nativeInputs = PatternRecipeTransfer.selectInputs(menu, view);
        var output = PatternRecipeTransfer.output(view, Minecraft.getInstance().player.registryAccess());
        return TerminalViewerRecipeTransfer.prepare(menu, holder == null ? null : holder.value(),
                nativeInputs == null ? inputs(recipe, menu) : nativeInputs,
                output == null ? outputs(recipe) : ObjectList.of(output), false, type, id);
    }

    private static ObjectList<@Nullable GenericStack> outputs(EmiRecipe recipe) {
        ObjectList<@Nullable GenericStack> outputs = new ObjectArrayList<>();
        for (var stack : recipe.getOutputs()) outputs.add(EmiStackHelper.toGenericStack(stack));
        return outputs;
    }
}
