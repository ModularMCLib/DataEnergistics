package com.fish_dan_.data_energistics.common.enchantment;

/**
 * Marks portable FE stores whose real capacity and rates follow Expansion, independently of placed blocks.
 * After enchantment changes, clamp only excess energy on the owning thread and only on the supplied stack.
 * The inherited operation requires a non-null stack and leaves the original transfer permissions unchanged.
 */
public interface ExpansionToolCapacity extends ExpansionItemCapacity {}
