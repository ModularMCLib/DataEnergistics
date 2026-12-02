package com.fish_dan_.data_energistics.api.registry.recipe;

import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;

import net.minecraft.resources.ResourceLocation;

/**
 * Resolves the stable recipe identity represented by one supported encoded-pattern implementation.
 *
 * <p>
 * Resolvers extend Trinity support for patterns whose recipe identity is not one of AE2's built-in encoded
 * components. Register them during common registration and keep lookups free of side effects.
 * </p>
 */
public interface TrinityPatternRecipeIdResolver {

    /**
     * @return stable registration identity used in resolution diagnostics
     */
    ResourceLocation id();

    /**
     * Reports whether this resolver owns the supplied decoded pattern.
     *
     * @param pattern decoded molecular-assembler-compatible pattern
     * @return whether {@link #recipeId(IMolecularAssemblerSupportedPattern)} may be called
     */
    boolean supports(IMolecularAssemblerSupportedPattern pattern);

    /**
     * Returns the stable recipe selected by a previously accepted pattern.
     *
     * @param pattern pattern accepted by {@link #supports(IMolecularAssemblerSupportedPattern)}
     * @return non-null stable recipe ID
     */
    ResourceLocation recipeId(IMolecularAssemblerSupportedPattern pattern);
}
