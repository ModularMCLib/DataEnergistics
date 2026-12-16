package com.fish_dan_.data_energistics.integration.viewer.jei.recipe;

import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.ExpansionAnvilRecipeView;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;

import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.registration.IRecipeRegistration;

public final class ExpansionAnvilJeiRecipes {

    private ExpansionAnvilJeiRecipes() {}

    public static void register(IRecipeRegistration registration, RegistryAccess registries) {
        var factory = registration.getVanillaRecipeFactory();
        registration.addRecipes(RecipeTypes.ANVIL, ExpansionAnvilRecipeView.fromRegistry(registries.registryOrThrow(Registries.ENCHANTMENT)).stream()
                .map(recipe -> factory.createAnvilRecipe(recipe.baseInput(), ObjectLists.singleton(recipe.book()), ObjectLists.singleton(recipe.output()), recipe.id()))
                .collect(ObjectImmutableList.toList()));
    }

    public static boolean isGeneratedDuplicate(IJeiAnvilRecipe recipe) {
        var leftInputs = recipe.getLeftInputs();
        var rightInputs = recipe.getRightInputs();
        return recipe.getUid() == null && leftInputs.size() == 1 && ExpansionAnvilRecipeView.isExpansionCell(leftInputs.getFirst()) &&
                !rightInputs.isEmpty() && rightInputs.stream().allMatch(ExpansionAnvilRecipeView::isExpansionBook);
    }
}
