package com.fish_dan_.data_energistics.api.registry.matching;

import com.fish_dan_.data_energistics.api.crafting.matching.RecipeMatchingRuleAdapter;

import org.jspecify.annotations.NullMarked;

/**
 * Global recipe matching declarations, available during common plugin registration.
 */
@NullMarked
public interface RecipeMatchingRegistry {

    /**
     * Registers a non-null stateless adapter identified by a stable plugin-owned ID.
     */
    void register(RecipeMatchingRuleAdapter adapter);
}
