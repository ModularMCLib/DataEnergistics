package com.fish_dan_.data_energistics.common.enchantment;

/**
 * Updates a block's storage limits without replacing its native capability objects.
 * Called on the owning thread after construction and before saved contents are restored.
 * Implementations must recompute from the native base, never the expanded value.
 */
public interface ExpansionCapacity {

    /**
     * Applies the level already validated by the block entity.
     * This may clamp excess energy when capacity falls. Tanks retain their contents for extraction.
     */
    void dataEnergistics$updateExpansionCapacity(int level);
}
