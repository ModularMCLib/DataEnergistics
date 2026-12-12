package com.fish_dan_.data_energistics.integration.viewer.jei.transfer;

import com.fish_dan_.data_energistics.client.gui.OrderPackageGhostIngredient;
import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.client.terminal.encoding.TerminalViewerRecipeTransfer;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalMachineRecipe;
import com.fish_dan_.data_energistics.core.mixins.normal.mezz.jei.library.transfer.BasicRecipeTransferHandlerAccessor;
import com.fish_dan_.data_energistics.integration.viewer.jei.ingredient.DataResourceJeiIngredient;
import com.fish_dan_.data_energistics.integration.viewer.jei.ingredient.JeiGenericStackIngredientResolver;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.PatternRecipeTransfer;

import appeng.api.stacks.GenericStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.common.transfer.RecipeTransferErrorInternal;
import mezz.jei.gui.recipes.RecipesGui;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Uses JEI's real input/output roles and the existing recipe identity bridge for the overlay. */
@NullMarked
public final class PlayerTerminalJeiRecipeTransfer {

    private PlayerTerminalJeiRecipeTransfer() {}

    public static @Nullable CompoundTag prepareCapability(AbstractContainerMenu menu, IRecipeLayoutDrawable<?> layout) {
        var recipe = TerminalViewerRecipeTransfer.capabilityRecipe(menu, JeiPatternTransferContextBridge.resolveRecipeId(layout));
        if (recipe == null) return null;
        var inputs = new ObjectArrayList<GenericStack>();
        for (var slot : layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT)) {
            var alternatives = new ObjectArrayList<GenericStack>();
            slot.getAllIngredients().forEach(ingredient -> {
                var stack = JeiGenericStackIngredientResolver.toGenericStack(ingredient);
                if (stack != null && stack.amount() > 0) alternatives.add(stack);
            });
            var input = TerminalViewerRecipeTransfer.chooseCapabilityInput(menu, alternatives);
            if (input == null) return TerminalViewerRecipeTransfer.capabilityRequest(recipe, ObjectList.of());
            inputs.add(input);
        }
        return TerminalViewerRecipeTransfer.capabilityRequest(recipe, inputs);
    }

    public static boolean recipeScreen(@Nullable Screen screen) {
        return screen instanceof RecipesGui;
    }

    public static Optional<IRecipeTransferError> transfer(AbstractContainerMenu menu, IRecipeLayoutDrawable<?> layout, boolean submit) {
        var data = prepare(menu, layout);
        if (data == null) return Optional.of(RecipeTransferErrorInternal.INSTANCE);
        if (submit) TerminalOverlayClient.transferRecipe(menu, data);
        return Optional.empty();
    }

    private static @Nullable CompoundTag prepare(AbstractContainerMenu menu, IRecipeLayoutDrawable<?> layout) {
        var view = layout.getRecipe();
        var type = JeiPatternTransferContextBridge.resolve(layout).recipeTypeId();
        var id = JeiPatternTransferContextBridge.resolveRecipeId(layout);
        var ordered = PatternRecipeTransfer.orderedRecipe(view);
        if (ordered != null)
            return TerminalViewerRecipeTransfer.prepare(menu, null, ordered.inputs(), ordered.outputs(), true, type, id);

        Recipe<?> recipe = view instanceof RecipeHolder<?> holder ? holder.value() : view instanceof Recipe<?> value ? value : null;
        var nativeInputs = PatternRecipeTransfer.selectInputs(menu, view);
        var output = PatternRecipeTransfer.output(view, Minecraft.getInstance().player.registryAccess());
        return TerminalViewerRecipeTransfer.prepare(menu, recipe,
                nativeInputs == null ? stacks(menu, layout, RecipeIngredientRole.INPUT) : nativeInputs,
                output == null ? stacks(menu, layout, RecipeIngredientRole.OUTPUT) : ObjectList.of(output),
                false, type, id);
    }

    /** Client-side lookup only. Return null when JEI supplies no applicable basic slot mapping. */
    @SuppressWarnings("unchecked") // The accessor exposes the same C/R parameters JEI registered on this handler.
    public static <C extends AbstractContainerMenu, R> @Nullable ObjectList<Slot> recipeSlots(
                                                                                              C menu, R recipe, IRecipeTransferHandler<C, R> handler) {
        if (!(handler instanceof BasicRecipeTransferHandlerAccessor<?, ?>)) return null;
        var info = ((BasicRecipeTransferHandlerAccessor<C, R>) handler).dataEnergistics$getTransferInfo();
        return info.canHandle(menu, recipe) ? new ObjectArrayList<>(info.getRecipeSlots(menu, recipe)) : null;
    }

    public static <C extends AbstractContainerMenu, R> @Nullable CompoundTag prepareHost(
                                                                                         C menu, IRecipeLayoutDrawable<R> layout, IRecipeTransferHandler<C, R> handler) {
        var slots = recipeSlots(menu, layout.getRecipe(), handler);
        if (slots == null) return null;
        var category = layout.getRecipeCategory().getRecipeType();
        if (category.equals(RecipeTypes.CRAFTING) || category.equals(RecipeTypes.SMITHING) || category.equals(RecipeTypes.STONECUTTING)) {
            Recipe<?> recipe = layout.getRecipe() instanceof RecipeHolder<?> holder ? holder.value() :
                    layout.getRecipe() instanceof Recipe<?> value ? value : null;
            return TerminalViewerRecipeTransfer.hostTargets(menu, recipe, slots, stacks(menu, layout, RecipeIngredientRole.INPUT));
        }
        var id = JeiPatternTransferContextBridge.resolveRecipeId(layout);
        var level = Minecraft.getInstance().level;
        if (id == null || level == null) return null;
        var recipe = level.getRecipeManager().byKey(id).orElse(null);
        if (recipe == null) return null;
        if (TerminalMachineRecipe.isMachine(recipe.value())) {
            var inputs = new ObjectArrayList<ObjectList<GenericStack>>();
            for (var slot : layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT)) {
                var alternatives = new ObjectArrayList<GenericStack>();
                for (var ingredient : slot.getAllIngredients().toList()) {
                    if (!(ingredient.getIngredient() instanceof ItemStack item)) return null;
                    if (item.isEmpty()) continue;
                    var stack = GenericStack.fromItemStack(item);
                    if (stack != null) alternatives.add(stack);
                }
                inputs.add(alternatives);
            }
            return TerminalViewerRecipeTransfer.machineTargets(menu, recipe, slots, inputs);
        }
        return TerminalViewerRecipeTransfer.hostTargets(menu, recipe.value(), slots, stacks(menu, layout, RecipeIngredientRole.INPUT));
    }

    private static ObjectList<@Nullable GenericStack> stacks(AbstractContainerMenu menu, IRecipeLayoutDrawable<?> layout, RecipeIngredientRole role) {
        ObjectList<@Nullable GenericStack> result = new ObjectArrayList<>();
        for (var slot : layout.getRecipeSlotsView().getSlotViews(role)) {
            if (role == RecipeIngredientRole.OUTPUT) {
                Object value = slot.getDisplayedIngredient().map(ingredient -> ingredient.getIngredient()).orElse(null);
                result.add(value == null ? null : value instanceof DataResourceJeiIngredient resource ? resource.asGenericStack() : OrderPackageGhostIngredient.toGenericStack(value));
                continue;
            }
            ObjectList<GenericStack> alternatives = new ObjectArrayList<>();
            slot.getAllIngredients().forEach(ingredient -> {
                Object value = ingredient.getIngredient();
                GenericStack stack = value instanceof DataResourceJeiIngredient resource ? resource.asGenericStack() : OrderPackageGhostIngredient.toGenericStack(value);
                if (stack != null) alternatives.add(stack);
            });
            result.add(TerminalViewerRecipeTransfer.choose(menu, alternatives, -1));
        }
        return result;
    }
}
