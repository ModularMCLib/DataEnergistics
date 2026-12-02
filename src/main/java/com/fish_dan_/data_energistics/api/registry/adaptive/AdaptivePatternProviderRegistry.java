package com.fish_dan_.data_energistics.api.registry.adaptive;

/**
 * Registration-stage surface for adaptive pattern-provider definitions.
 *
 * <p>
 * Register definitions during the common plugin callback, before runtime matching starts.
 * </p>
 */
public interface AdaptivePatternProviderRegistry {

    /**
     * Registers one provider definition with a stable ID.
     *
     * @param registration complete provider definition
     */
    void register(AdaptivePatternProviderRegistration registration);
}
