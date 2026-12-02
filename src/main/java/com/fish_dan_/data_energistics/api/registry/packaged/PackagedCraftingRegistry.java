package com.fish_dan_.data_energistics.api.registry.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;

/**
 * Registers real-machine packaged crafting adapters during the common plugin callback.
 * Adapters are shared and must not retain per-provider state.
 */
@FunctionalInterface
public interface PackagedCraftingRegistry {

    /** Registers a non-null adapter under the stable ID used to restore its saved operations. */
    void register(PackagedMachineAdapter adapter);
}
