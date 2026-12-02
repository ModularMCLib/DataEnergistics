package com.fish_dan_.data_energistics.integration.viewer.xei.transfer;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.integration.magic.forbiddenarcanus.viewer.HephaestusRitualIdentity;
import com.fish_dan_.data_energistics.integration.magic.goety.transfer.GoetyPatternTransfer;
import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.DataChargePressRecipeView;
import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.DataRipperReassemblerRecipeView;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import org.jspecify.annotations.Nullable;

/** Resolves the exact native recipe behind a viewer object, without guessing from its displayed ingredients. */
public final class ViewerRecipeIdentity {

    private ViewerRecipeIdentity() {}

    public static @Nullable ResourceLocation resolve(Object recipe, Iterable<RecipeHolder<?>> recipes,
                                                     @Nullable RegistryAccess registries) {
        switch (recipe) {
            case DataChargePressRecipeView view -> {
                return view.patternRecipeId();
            }
            case DataRipperReassemblerRecipeView view -> {
                return view.patternRecipeId();
            }
            case RecipeHolder<?> holder -> {
                return holder.id();
            }
            case Recipe<?> ignored -> {
                for (var holder : recipes) if (holder.value() == recipe) return holder.id();
            }
            default -> {}
        }
        if (MOD.GOETY.isLoaded()) {
            var goety = GoetyPatternTransfer.recipeId(recipe);
            if (goety != null) return goety;
        }
        if (registries != null && MOD.FORBIDDEN_ARCANUS.isLoaded()) {
            return HephaestusRitualIdentity.resolve(recipe, registries);
        }
        return null;
    }
}
