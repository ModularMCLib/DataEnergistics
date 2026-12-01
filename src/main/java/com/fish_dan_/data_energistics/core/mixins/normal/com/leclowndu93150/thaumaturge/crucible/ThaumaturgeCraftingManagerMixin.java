package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.crucible;

import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativeRecipeSelection;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.recipe.ThaumaturgeCraftingManager;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipeInput;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = ThaumaturgeCraftingManager.class, remap = false)
abstract class ThaumaturgeCraftingManagerMixin {

    @Inject(method = "findMatchingCrucibleRecipe", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$packagedRecipe(ServerLevel level, Player player, AspectList aspects, ItemStack catalyst,
                                                       CallbackInfoReturnable<CrucibleRecipe> cir) {
        var selected = NativeRecipeSelection.selected(player);
        if (selected != null && selected.value() instanceof CrucibleRecipe recipe) {
            cir.setReturnValue(recipe.matches(new CrucibleRecipeInput(catalyst, aspects), level) ? recipe : null);
        }
    }
}
