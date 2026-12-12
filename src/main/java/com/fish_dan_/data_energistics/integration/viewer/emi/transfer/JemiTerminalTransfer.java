package com.fish_dan_.data_energistics.integration.viewer.emi.transfer;

import com.fish_dan_.data_energistics.integration.viewer.jei.transfer.PlayerTerminalJeiRecipeTransfer;
import com.fish_dan_.data_energistics.integration.viewer.jei.transfer.TerminalJeiHandlerSupply;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.common.util.TriState;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.jemi.JemiPlugin;
import dev.emi.emi.jemi.JemiRecipe;
import dev.emi.emi.jemi.JemiRecipeHandler;
import it.unimi.dsi.fastutil.objects.ObjectList;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.common.transfer.RecipeTransferLifecycleManager;
import org.jspecify.annotations.NullMarked;

import java.util.function.Function;

/** Resolve JEMI's native slot mapping or transfer handler only when both viewers are loaded. */
@NullMarked
final class JemiTerminalTransfer {

    private JemiTerminalTransfer() {}

    static <C extends AbstractContainerMenu> TriState offer(EmiCraftContext<C> context, EmiRecipe recipe, EmiRecipeHandler<C> host,
                                                            boolean submit, Function<ObjectList<Slot>, TriState> mapped) {
        return host instanceof JemiRecipeHandler<C, ?> bridge && recipe instanceof JemiRecipe<?> view ?
                offer(context, view, bridge.handler, submit, mapped) : TriState.DEFAULT;
    }

    private static <C extends AbstractContainerMenu, R, V> TriState offer(EmiCraftContext<C> context, JemiRecipe<V> view,
                                                                          IRecipeTransferHandler<C, R> handler, boolean submit, Function<ObjectList<Slot>, TriState> mapped) {
        var type = handler.getRecipeType();
        if (type == null || !type.getRecipeClass().isInstance(view.recipe)) return TriState.DEFAULT;
        var recipe = type.getRecipeClass().cast(view.recipe);
        var menu = context.getScreenHandler();
        var slots = PlayerTerminalJeiRecipeTransfer.recipeSlots(menu, recipe, handler);
        if (slots != null) return mapped.apply(slots);
        if (!TerminalJeiHandlerSupply.supports(menu, recipe, handler)) return TriState.DEFAULT;
        var runtime = JemiPlugin.runtime;
        if (runtime == null) return TriState.DEFAULT;
        var focus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
        var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(view.category, view.recipe, focus).orElse(null);
        if (layout == null) return TriState.DEFAULT;
        var lifecycle = new RecipeTransferLifecycleManager(runtime.getRecipeTransferManager().getRecipeTransferListeners());
        var error = TerminalJeiHandlerSupply.transfer(context.getScreen(), recipe, layout.getRecipeSlotsView(), handler, lifecycle,
                context.getAmount() > 1, submit);
        return error.isEmpty() || error.get().getType().allowsTransfer ? TriState.TRUE : TriState.FALSE;
    }
}
