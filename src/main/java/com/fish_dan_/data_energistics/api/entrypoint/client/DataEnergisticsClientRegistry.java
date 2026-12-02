package com.fish_dan_.data_energistics.api.entrypoint.client;

import com.fish_dan_.data_energistics.api.registry.adaptive.client.AdaptivePatternProviderToolbarRegistry;
import com.fish_dan_.data_energistics.api.registry.provider.client.PatternProviderScreenRegistry;

import org.jspecify.annotations.NullMarked;

/**
 * Registers client extensions during the queued client setup callback. Extensions are kept by the feature that invokes
 * them.
 */
@NullMarked
public interface DataEnergisticsClientRegistry {

    /** Returns the Adaptive Pattern Provider toolbar factory registry. */
    AdaptivePatternProviderToolbarRegistry adaptivePatternProviderToolbar();

    /** Returns the native provider screen registry. */
    PatternProviderScreenRegistry patternProviderScreens();

    /** Registers a recipe transfer adapter during client plugin registration. */
    void registerPatternRecipeTransfer(PatternRecipeTransferAdapter adapter);

    /** Registers a choice for the processing editor's recipe information menu during client setup. */
    void registerPatternInfo(PatternInfoEntry entry);
}
