package com.fish_dan_.data_energistics.api.registry.reusable;

import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRuleAdapter;

/**
 * Registers authoritative reusable-input rules during common plugin registration. Rules are queried on the
 * server thread during crafting.
 */
@FunctionalInterface
public interface ReusableInputRegistry {

    /**
     * @param adapter stateless rule source with a unique stable ID
     * @throws IllegalStateException when registration is closed or the adapter ID is already registered
     */
    void register(ReusableInputRuleAdapter adapter);
}
