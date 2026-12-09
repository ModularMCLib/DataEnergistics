package com.fish_dan_.data_energistics.common.enchantment.photosynthesis;

import net.minecraft.world.item.ItemStack;

/** Tracks the active interval for the helmet currently worn by one entity. */
public final class PhotosynthesisRepairProgress {

    private ItemStack helmet = ItemStack.EMPTY;
    private int rank;
    private boolean repairHelmet;
    private int elapsed;

    boolean advance(ItemStack helmet, int rank, boolean repairHelmet, int interval) {
        if (this.helmet != helmet || this.rank != rank || this.repairHelmet != repairHelmet) {
            this.helmet = helmet;
            this.rank = rank;
            this.repairHelmet = repairHelmet;
            elapsed = 0;
        }
        if (++elapsed < interval) return false;
        elapsed = 0;
        return true;
    }
}
