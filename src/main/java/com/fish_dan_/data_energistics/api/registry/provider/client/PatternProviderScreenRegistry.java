package com.fish_dan_.data_energistics.api.registry.provider.client;

import org.jspecify.annotations.NullMarked;

/**
 * Registers native provider screen factories during client setup. Factories run later on the screen's
 * client thread. Native screens need no DE interfaces or constructors.
 */
@NullMarked
public interface PatternProviderScreenRegistry {

    /**
     * Registers one non-null screen factory for the declared menu class.
     */
    void register(PatternProviderScreenRegistration registration);
}
