package com.fish_dan_.data_energistics.common.enchantment;

import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.NullMarked;

/**
 * Keeps stored energy within the capacity of an energy block item after the grindstone changes its enchantments.
 * Called on the menu thread with the newly prepared result stack. The input item is not mutated.
 */
@NullMarked
public interface ExpansionItemCapacity {

    /** Discards only the part of the charge above the item's current capacity. */
    void dataEnergistics$clampEnergy(ItemStack stack);
}
