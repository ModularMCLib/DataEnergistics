package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.workbench;

import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativeRecipeSelection;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;

import com.leclowndu93150.thaumaturge.api.recipe.IArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneRecipe;
import com.leclowndu93150.thaumaturge.content.workbench.ArcaneCraftingTransactions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = ArcaneCraftingTransactions.class, remap = false)
abstract class ArcaneCraftingTransactionsMixin {

    @ModifyExpressionValue(method = "match",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/item/crafting/RecipeManager;getAllRecipesFor(Lnet/minecraft/world/item/crafting/RecipeType;)Ljava/util/List;"))
    private static List<RecipeHolder<?>> dataEnergistics$exactRecipe(List<RecipeHolder<?>> candidates, ServerLevel level,
                                                                     ServerPlayer player, IArcaneCraftingInput input) {
        return NativeRecipeSelection.exact(candidates, player);
    }

    @WrapOperation(method = "match",
                   at = @At(value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/api/recipe/IArcaneRecipe;doesPassGate(Lnet/minecraft/world/entity/player/Player;)Z"))
    private static boolean dataEnergistics$authorized(IArcaneRecipe recipe, Player player, Operation<Boolean> original) {
        return NativeRecipeSelection.grants(player, recipe) || original.call(recipe, player);
    }
}
