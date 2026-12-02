package com.fish_dan_.data_energistics.api.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;

/**
 * Client-phase plugin for {@link DataEnergisticsEntrypoint#clientOnly()} entries.
 * Implementations must be public with a public no-argument constructor. Registration runs once on the client
 * thread during queued setup. Register factories for widgets so that each screen can create its own instances.
 */
@FunctionalInterface
public interface DataEnergisticsClientPlugin {

    /**
     * Registers client extensions. Registration errors are reported during client setup.
     *
     * @param registry non-null registration surface, usable only within this callback
     */
    void register(DataEnergisticsClientRegistry registry);
}
