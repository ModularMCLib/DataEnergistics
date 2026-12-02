package com.fish_dan_.data_energistics.core.mixins.normal.appeng.integration.modules.emi;

import com.fish_dan_.data_energistics.integration.magic.goety.transfer.GoetyPatternTransfer;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.emi.EmiEncodePatternHandler;
import appeng.menu.me.items.PatternEncodingTermMenu;

import net.minecraft.world.item.crafting.RecipeHolder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.jemi.JemiRecipe;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Restriction(require = { @Condition("emi"), @Condition("jei"), @Condition("goety") })
@Mixin(value = EmiEncodePatternHandler.class, remap = false)
abstract class GoetyEmiEncodePatternHandlerMixin {

    @WrapOperation(
                   method = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Lnet/minecraft/world/item/crafting/RecipeHolder;Ldev/emi/emi/api/recipe/EmiRecipe;Z)Lappeng/integration/modules/emi/AbstractRecipeHandler$Result;",
                   at = @At(value = "INVOKE", target = "Lappeng/integration/modules/itemlists/EncodingHelper;encodeProcessingRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Ljava/util/List;Ljava/util/List;)V"))
    private void dataEnergistics$transferGoetyExample(PatternEncodingTermMenu target, List<List<GenericStack>> inputs,
                                                      List<GenericStack> outputs, Operation<Void> original,
                                                      PatternEncodingTermMenu menu, @Nullable RecipeHolder<?> holder, EmiRecipe recipe) {
        if (!(recipe instanceof JemiRecipe<?> jemi) || !GoetyPatternTransfer.encode(target, jemi.recipe, inputs)) {
            original.call(target, inputs, outputs);
        }
    }
}
