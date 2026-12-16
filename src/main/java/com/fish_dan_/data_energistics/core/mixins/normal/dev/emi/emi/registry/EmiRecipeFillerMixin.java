package com.fish_dan_.data_energistics.core.mixins.normal.dev.emi.emi.registry;

import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.integration.viewer.emi.transfer.PlayerTerminalEmiRecipeTransfer;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.registry.EmiRecipeFiller;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("emi"))
@Mixin(value = EmiRecipeFiller.class, remap = false)
@NullMarked
public abstract class EmiRecipeFillerMixin {

    @Inject(method = "getFirstValidHandler", at = @At("RETURN"), cancellable = true)
    private static <T extends AbstractContainerMenu> void dataEnergistics$useMiniEncoder(EmiRecipe recipe, @Nullable AbstractContainerScreen<T> screen,
                                                                                         CallbackInfoReturnable<EmiRecipeHandler<T>> cir) {
        if (screen == null) return;
        var menu = screen.getMenu();
        if (TerminalOverlayClient.ownsInventoryRecipeTransfer(menu)) {
            cir.setReturnValue(new PlayerTerminalEmiRecipeTransfer<>(null));
        } else if (TerminalOverlayClient.encodingWorkspace(menu) != null || TerminalOverlayClient.canSupplyRecipe(menu)) {
            cir.setReturnValue(new PlayerTerminalEmiRecipeTransfer<>(cir.getReturnValue()));
        }
    }
}
