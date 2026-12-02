package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.infusion;

import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativeRecipeSelection;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;

import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionJobRecipe;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipeMatcher;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = InfusionRecipeMatcher.class, remap = false)
abstract class InfusionRecipeMatcherMixin {

    @Inject(method = "find", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$packagedRecipe(ServerLevel level, Player player, InfusionInput input,
                                                       CallbackInfoReturnable<InfusionRecipeMatcher.Match> cir) {
        var selected = NativeRecipeSelection.selected(player);
        if (selected != null && selected.value() instanceof InfusionJobRecipe recipe) {
            cir.setReturnValue(recipe.matches(input, level) ? match(selected) : null);
        }
    }

    @SuppressWarnings("unchecked") // The injection verifies that the holder contains an InfusionJobRecipe.
    private static InfusionRecipeMatcher.Match match(RecipeHolder<?> recipe) {
        return new InfusionRecipeMatcher.Match((RecipeHolder<? extends InfusionJobRecipe>) recipe, false);
    }
}
