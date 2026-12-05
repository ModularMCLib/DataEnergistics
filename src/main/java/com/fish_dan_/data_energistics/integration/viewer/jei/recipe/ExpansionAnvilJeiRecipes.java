package com.fish_dan_.data_energistics.integration.viewer.jei.recipe;

import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.ExpansionAnvilRecipeView;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.registration.IRecipeRegistration;

import java.util.List;

public final class ExpansionAnvilJeiRecipes {

    private ExpansionAnvilJeiRecipes() {}

    public static void register(IRecipeRegistration registration, RegistryAccess registries) {
        var factory = registration.getVanillaRecipeFactory();
        registration.addRecipes(RecipeTypes.ANVIL, ExpansionAnvilRecipeView.fromRegistry(registries.registryOrThrow(Registries.ENCHANTMENT)).stream()
                .map(recipe -> factory.createAnvilRecipe(recipe.baseInput(), List.of(recipe.book()), List.of(recipe.output()), recipe.id()))
                .toList());
    }

    public static boolean isGeneratedDuplicate(IJeiAnvilRecipe recipe) {
        return recipe.getUid() == null && recipe.getLeftInputs().size() == 1 && ExpansionAnvilRecipeView.isEnergyCell(recipe.getLeftInputs().getFirst()) && !recipe.getRightInputs().isEmpty() && recipe.getRightInputs().stream().allMatch(ExpansionAnvilRecipeView::isExpansionBook);
    }
}
