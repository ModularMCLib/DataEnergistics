/*
 * CalculatorCirrus, adapted under MIT. Copyright (c) 2024 vfyjxf.
 * Upstream c9ae9cf0b20008432c1a0c1fd93fd9f088287f96.
 * Full original license: META-INF/licenses/CalculatorCirrus-MIT.txt.
 */
package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

/**
 * Disposal / reuse policy for non-target steady-state surplus byproducts.
 */
public enum ByproductPolicy {
    /** Allow surplus to be voided or stored without blocking the line. */
    allowSurplus,
    /** Penalize unconsumed surplus so the solver prefers recycling or downstream reuse. */
    preferRecycle,
    /** Hard constraint: zero surplus allowed (prevents line jamming). */
    forbidSurplus,
    /** Credit surplus as a capped revenue offset (displayed as {@code +byproduct} in UI). */
    valued
}
