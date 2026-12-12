package com.fish_dan_.data_energistics.integration.viewer.emi.transfer;

import com.fish_dan_.data_energistics.integration.viewer.jei.transfer.PlayerTerminalJeiRecipeTransfer;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.jemi.JemiRecipe;
import dev.emi.emi.jemi.JemiRecipeHandler;
import it.unimi.dsi.fastutil.objects.ObjectList;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Unwrap JEMI's registered slot mapping only when both viewers are loaded. */
@NullMarked
final class JemiTerminalTransfer {

    private JemiTerminalTransfer() {}

    static <C extends AbstractContainerMenu> @Nullable ObjectList<Slot> slots(C menu, EmiRecipe recipe, EmiRecipeHandler<C> host) {
        if (!(host instanceof JemiRecipeHandler<C, ?> bridge) || !(recipe instanceof JemiRecipe<?> view)) return null;
        return slots(menu, view.recipe, bridge.handler);
    }

    private static <C extends AbstractContainerMenu, R> @Nullable ObjectList<Slot> slots(C menu, Object view, IRecipeTransferHandler<C, R> handler) {
        var type = handler.getRecipeType().getRecipeClass();
        return type.isInstance(view) ? PlayerTerminalJeiRecipeTransfer.recipeSlots(menu, type.cast(view), handler) : null;
    }
}
