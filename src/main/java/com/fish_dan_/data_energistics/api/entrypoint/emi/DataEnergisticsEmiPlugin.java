package com.fish_dan_.data_energistics.api.entrypoint.emi;

/**
 * EMI-phase extension point for integrations supplied by another mod.
 *
 * <p>
 * Implementations must be public, expose a public no-argument constructor, and be annotated with
 * {@link DataEnergisticsEmiEntrypoint}. EMI owns the lifetime of the resulting handlers.
 * </p>
 */
@FunctionalInterface
public interface DataEnergisticsEmiPlugin {

    /**
     * Registers handlers within EMI's current registration callback. EMI can repeat this phase on reload.
     *
     * @param registry current EMI registration surface
     */
    void register(DataEnergisticsEmiRegistry registry);
}
