package com.fish_dan_.data_energistics.common.enchantment;

import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.NullMarked;

/**
 * Keeps an item's charge within its new capacity when Expansion is reduced or removed.
 * Called on the owning thread after the new enchantments have been applied to the supplied stack.
 */
@NullMarked
public interface ExpansionItemCapacity {

    /** Discards only the part of the charge above the item's current capacity. */
    void dataEnergistics$clampEnergy(ItemStack stack);
}
