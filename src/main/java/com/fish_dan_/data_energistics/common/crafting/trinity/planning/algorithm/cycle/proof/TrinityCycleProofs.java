package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.mip.template.TrinityMipCoefficientTemplate;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityStronglyConnectedComponent;

import appeng.api.stacks.AEKey;

import org.jspecify.annotations.Nullable;

/**
 * Request-local access to immutable, quantity-independent cycle evidence. The solver asks only for components
 * reached by demand. Calls run on the owning worker and may populate the Grid cache or propagate a cache failure.
 */
public interface TrinityCycleProofs {

    /** Returns a structural proof for the demanded component key, or null if uniqueness cannot be proven. */
    @Nullable
    TrinityCycleUnitProof unit(TrinityStronglyConnectedComponent component, AEKey reservoir);

    /** Returns sparse coefficients for a joint search after deterministic planning has declined the component. */
    TrinityMipCoefficientTemplate template(TrinityStronglyConnectedComponent component);
}
