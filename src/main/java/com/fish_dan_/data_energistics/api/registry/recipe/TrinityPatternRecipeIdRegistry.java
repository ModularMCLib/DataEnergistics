package com.fish_dan_.data_energistics.api.registry.recipe;

/**
 * Common-setup declaration surface for Trinity pattern recipe-ID resolvers.
 */
public interface TrinityPatternRecipeIdRegistry {

    /**
     * Registers one resolver during the common plugin callback.
     *
     * @param resolver uniquely identified resolver
     */
    void register(TrinityPatternRecipeIdResolver resolver);
}
