package com.fish_dan_.data_energistics.api.registry.tower.energy;

import com.fish_dan_.data_energistics.common.blockentity.tower.energy.registry.TowerEnergyEndpointIntegration;

/**
 * Registers energy adapters during the common plugin callback. Runtime dispatch invokes the declared adapters.
 */
public interface TowerEnergyIntegrationRegistry {

    /** Registers a non-null adapter with a stable ID. */
    void register(TowerEnergyEndpointIntegration integration);
}
