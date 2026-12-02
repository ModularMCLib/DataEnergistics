package com.fish_dan_.data_energistics.core.mixins.normal.appeng.integration.modules.emi;

import com.fish_dan_.data_energistics.integration.magic.thaumaturge.transfer.ThaumaturgePatternTransfer;
import com.fish_dan_.data_energistics.integration.viewer.emi.transfer.EmiPatternTransferContextBridge;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.emi.EmiEncodePatternHandler;
import appeng.menu.me.items.PatternEncodingTermMenu;

import net.minecraft.world.item.crafting.RecipeHolder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.emi.api.recipe.EmiRecipe;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** JEMI includes JEI's hidden lookup phials and crystals in its input list. Use the native recipe's inputs. */
@Restriction(require = { @Condition("emi"), @Condition("thaumaturge") })
@Mixin(value = EmiEncodePatternHandler.class, remap = false)
@NullMarked
abstract class ThaumaturgeEmiEncodePatternHandlerMixin {

    @WrapOperation(
                   method = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Lnet/minecraft/world/item/crafting/RecipeHolder;Ldev/emi/emi/api/recipe/EmiRecipe;Z)Lappeng/integration/modules/emi/AbstractRecipeHandler$Result;",
                   at = @At(value = "INVOKE", target = "Lappeng/integration/modules/emi/EmiStackHelper;ofInputs(Ldev/emi/emi/api/recipe/EmiRecipe;)Ljava/util/List;"))
    private List<List<GenericStack>> dataEnergistics$transferNativeInputs(EmiRecipe recipe,
                                                                          Operation<List<List<GenericStack>>> original,
                                                                          PatternEncodingTermMenu menu, @Nullable RecipeHolder<?> holder) {
        var inputs = ThaumaturgePatternTransfer.itemInputs(EmiPatternTransferContextBridge.backingRecipe(holder, recipe));
        return inputs == null ? original.call(recipe) : inputs;
    }
}
