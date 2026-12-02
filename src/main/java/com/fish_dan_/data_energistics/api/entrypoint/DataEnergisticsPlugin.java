package com.fish_dan_.data_energistics.api.entrypoint;

/**
 * Common registration entrypoint for integrations supplied by a mod.
 *
 * <p>
 * Implementations must be public, have a public no-argument constructor and be annotated with
 * {@link DataEnergisticsEntrypoint}. Registration runs during mod construction, before the registry
 * events. Use suppliers for values that will only become available after those events.
 * </p>
 */
@FunctionalInterface
public interface DataEnergisticsPlugin {

    /**
     * Declares all extensions owned by this plugin.
     *
     * @param registry common registration surface, usable only within this callback
     */
    void register(DataEnergisticsRegistry registry);
}
