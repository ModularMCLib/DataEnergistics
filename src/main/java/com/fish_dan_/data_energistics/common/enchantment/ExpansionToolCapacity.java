package com.fish_dan_.data_energistics.common.enchantment;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Identifies item capabilities whose native storage uses the shared expansion limits.
 * Call on the owning thread with the same stack used to get the capability.
 */
@NullMarked
public interface ExpansionToolCapacity extends ExpansionItemCapacity {

    /** Returns whether this capability exposes expandable storage for the supplied stack. */
    boolean dataEnergistics$supportsExpansion(ItemStack stack);

    /** Updates tooltip lines that use a separate, unexpanded capacity. */
    default void dataEnergistics$updateTooltip(List<Component> lines) {}

    /** Returns the energy bar width when the item uses a separate, unexpanded capacity. */
    default int dataEnergistics$barWidth(ItemStack stack, int original) {
        return original;
    }
}
