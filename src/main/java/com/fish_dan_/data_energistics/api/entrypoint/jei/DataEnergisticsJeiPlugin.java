package com.fish_dan_.data_energistics.api.entrypoint.jei;

/**
 * JEI-phase extension point for integrations supplied by another mod.
 *
 * <p>
 * Implementations must be public, expose a public no-argument constructor, and be annotated with
 * {@link DataEnergisticsJeiEntrypoint}. JEI owns the lifetime of the resulting handlers.
 * </p>
 */
@FunctionalInterface
public interface DataEnergisticsJeiPlugin {

    /**
     * Declares JEI integrations owned by this plugin.
     *
     * <p>
     * JEI may repeat this phase after recipes reload or the client reconnects. Use the supplied registry
     * within the current callback.
     * </p>
     *
     * @param registry current JEI transfer registration surface
     */
    void register(DataEnergisticsJeiRegistry registry);
}
