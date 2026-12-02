package com.fish_dan_.data_energistics.core.mixins.normal.tamaized.ae2jeiintegration.integration.modules.jei.transfer;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.common.menu.patternencoding.source.PatternEncodingSourceHelper;
import com.fish_dan_.data_energistics.integration.magic.goety.transfer.GoetyPatternTransfer;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.transfer.ThaumaturgePatternTransfer;
import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.DataRipperReassemblerRecipeView;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.PatternEncodingViewerContext;

import appeng.api.stacks.GenericStack;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.EncodingMode;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tamaized.ae2jeiintegration.integration.modules.jei.transfer.EncodePatternTransferHandler;

import java.util.List;

@Restriction(require = @Condition("ae2jeiintegration"))
@Mixin(value = EncodePatternTransferHandler.class, remap = false)
@NullMarked
public abstract class EncodePatternTransferHandlerMixin {

    @WrapOperation(
                   method = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Ljava/lang/Object;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
                   at = @At(value = "INVOKE", target = "Lappeng/integration/modules/itemlists/EncodingHelper;encodeProcessingRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Ljava/util/List;Ljava/util/List;)V"))
    private void dataEnergistics$transferGoetyExample(PatternEncodingTermMenu target, List<List<GenericStack>> inputs,
                                                      List<GenericStack> outputs, Operation<Void> original,
                                                      PatternEncodingTermMenu menu, Object recipe) {
        if (!MOD.GOETY.isLoaded() || !GoetyPatternTransfer.encode(target, recipe, inputs)) original.call(target, inputs, outputs);
    }

    @WrapOperation(
                   method = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Ljava/lang/Object;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
                   at = @At(value = "INVOKE", target = "Ltamaized/ae2jeiintegration/integration/modules/jei/GenericEntryStackHelper;ofInputs(Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;)Ljava/util/List;"))
    private List<List<GenericStack>> dataEnergistics$transferThaumaturgeInputs(IRecipeSlotsView slots, Operation<List<List<GenericStack>>> original,
                                                                               PatternEncodingTermMenu menu, Object recipe) {
        if (MOD.THAUMATURGE.isLoaded()) {
            var nativeRecipe = recipe instanceof RecipeHolder<?> holder ? holder.value() : recipe instanceof Recipe<?> value ? value : null;
            var inputs = ThaumaturgePatternTransfer.itemInputs(nativeRecipe);
            if (inputs != null) return inputs;
        }
        return original.call(slots);
    }

    @Inject(
            method = "transferRecipe(Lnet/minecraft/world/inventory/AbstractContainerMenu;Ljava/lang/Object;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
            at = @At("RETURN"))
    private void dataEnergistics$rememberPatternSource(AbstractContainerMenu menu, Object recipe,
                                                       IRecipeSlotsView recipeSlots, Player player,
                                                       boolean maxTransfer, boolean doTransfer,
                                                       CallbackInfoReturnable<Object> cir) {
        if (!doTransfer || cir.getReturnValue() != null) {
            return;
        }

        if (menu instanceof PatternEncodingTermMenu patternEncodingTermMenu) {
            Recipe<?> transferredRecipe = recipe instanceof RecipeHolder<?> holder ? holder.value() :
                    recipe instanceof Recipe<?> value ? value : null;
            EncodingMode transferMode = PatternEncodingViewerContext.resolveEncodingMode(transferredRecipe, false);
            if (transferMode == EncodingMode.PROCESSING && recipe instanceof DataRipperReassemblerRecipeView view) {
                PatternEncodingSourceHelper.rememberDataRipperTransferMetadata(
                        patternEncodingTermMenu,
                        view.keyInput(),
                        view.keyOutput(),
                        view.fluidInputs(),
                        view.fluidOutputs());
            } else {
                PatternEncodingSourceHelper.rememberDataRipperTransferMetadata(
                        patternEncodingTermMenu, transferMode, recipe, recipeSlots);
            }
        }
    }
}
