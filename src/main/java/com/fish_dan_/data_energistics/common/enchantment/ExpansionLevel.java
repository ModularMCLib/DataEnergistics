package com.fish_dan_.data_energistics.common.enchantment;

/**
 * Carries a placed energy block's expansion level independently of its native energy serialization.
 * Used by block entities and by containers that transfer the level when the block is upgraded.
 * Restore it on the owning thread before native energy is loaded or item components are applied.
 */
public interface ExpansionLevel {

    /** Returns the normalized level, or zero for an unenchanted or unsupported block, without changing energy. */
    int dataEnergistics$getExpansionLevel();

    /**
     * Restores a level and updates native capacity before energy deserialization.
     * The block entity bounds the level to the item enchantment range before passing it to a native container.
     * A capacity decrease discards excess energy.
     */
    void dataEnergistics$setExpansionLevel(int level);
}
