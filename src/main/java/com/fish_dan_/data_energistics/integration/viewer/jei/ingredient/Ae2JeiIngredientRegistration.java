package com.fish_dan_.data_energistics.integration.viewer.jei.ingredient;

import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverters;

/**
 * Registers Data Energistics custom JEI ingredients with the optional AE2 JEI Integration conversion registry.
 */
public final class Ae2JeiIngredientRegistration {

    private Ae2JeiIngredientRegistration() {}

    public static void register() {
        IngredientConverters.register(DataResourceAe2JeiIngredientConverter.INSTANCE);
    }
}
