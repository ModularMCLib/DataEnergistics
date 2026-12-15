package com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway;

import com.fish_dan_.data_energistics.common.crafting.trinity.capacity.TrinityCpuStorageCapacity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningInput;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressReporter;

/** Detached server-to-worker request. The gateway receives the same input and inventory without rebuilding either. */
public record TrinityInitialPlanningRequest(long requestId, TrinityPlanningInput input,
                                            TrinityCpuStorageCapacity maxTrinityCapacity, TrinityPlanningProgressReporter progress) {

    public TrinityInitialPlanningRequest {
        if (input == null || input.graph() == null || input.target() == null || input.requestedAmount() == null ||
                input.quantityMode() == null || input.inventory() == null || input.limits() == null ||
                maxTrinityCapacity == null || progress == null) {
            throw new IllegalStateException("A Trinity initial planning request is incomplete");
        }
        if (input.gridScope() <= 0L || requestId <= 0L || input.requestedAmount().signum() <= 0) {
            throw new IllegalStateException("A Trinity initial planning request requires positive Grid scope, identity and amount");
        }
    }
}
