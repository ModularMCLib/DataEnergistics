package com.fish_dan_.data_energistics.integration.viewer.emi.recipe;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.integration.viewer.xei.recipe.ExpansionAnvilRecipeView;

import net.minecraft.resources.ResourceLocation;

import dev.emi.emi.EmiPort;
import dev.emi.emi.EmiUtil;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.recipe.special.EmiAnvilEnchantRecipe;

import java.util.HashSet;
import java.util.Set;

public final class ExpansionAnvilEmiRecipes {

    private ExpansionAnvilEmiRecipes() {}

    public static void register(EmiRegistry registry) {
        Set<ResourceLocation> generatedIds = new HashSet<>();
        String enchantmentPath = EmiUtil.subId(ExpansionEnchantment.KEY.location());
        for (var recipe : ExpansionAnvilRecipeView.fromRegistry(EmiPort.getEnchantmentRegistry())) {
            registry.addRecipe(new EmiAnvilEnchantRecipe(recipe.item(), recipe.enchantment().value(), recipe.level(), recipe.id().withPrefix("/")));
            String generatedPath = "/anvil/enchanting/" + EmiUtil.subId(recipe.item()) + "/" + enchantmentPath + "/" + recipe.level();
            generatedIds.add(ResourceLocation.fromNamespaceAndPath("emi", generatedPath));
        }
        registry.removeRecipes(recipe -> generatedIds.contains(recipe.getId()));
    }
}
