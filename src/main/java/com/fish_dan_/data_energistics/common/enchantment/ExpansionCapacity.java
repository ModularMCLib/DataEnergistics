package com.fish_dan_.data_energistics.common.enchantment;

/**
 * Adapts a native storage's capacity without changing its transfer rules or replacing its capability object.
 * Implemented by supported energy blocks and their containers; invoked on their owning thread after construction
 * and before saved energy is restored. Implementations must recompute from the native base, never the expanded value.
 */
public interface ExpansionCapacity {

    /**
     * Applies the already normalized level from zero through V.
     * This may clamp existing energy when capacity falls, but must not fill newly available space.
     */
    void dataEnergistics$updateExpansionCapacity(int level);
}
