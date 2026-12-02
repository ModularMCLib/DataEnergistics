package com.fish_dan_.data_energistics.api.registry.provider;

import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRuntimeRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderWorkstationSourceRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.menu.PatternProviderMenuRegistration;

/**
 * Declaration facet for provider metadata and provider-lifecycle integrations.
 */
public interface PatternProviderRegistry {

    /**
     * Registers a provider declaration by its stable provider identity.
     *
     * @param registration metadata and lifecycle callbacks
     */
    void register(PatternProviderRegistration registration);

    /**
     * Registers callbacks for native provider types during the common registration callback.
     * Callbacks may inspect live server state only when invoked by the runtime.
     *
     * @param registration type matcher and optional runtime callbacks
     */
    void registerRuntime(PatternProviderRuntimeRegistration<?> registration);

    /**
     * Registers one native menu extension during the common registration callback. Both logical sides use the same
     * factory after native construction. The native menu itself need not implement a DE control interface.
     *
     * @param registration non-null native menu class and factory; one declaration is allowed per class
     */
    void registerMenu(PatternProviderMenuRegistration<?> registration);

    /** Registers custom workstation topology for one provider identity family. */
    void registerWorkstationSource(PatternProviderWorkstationSourceRegistration registration);
}
