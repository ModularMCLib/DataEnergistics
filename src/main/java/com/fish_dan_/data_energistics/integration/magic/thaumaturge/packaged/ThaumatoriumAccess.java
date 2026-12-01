package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;

/** Releases a packaged queue entry and reclaims only its unused deposits on the server thread. */
@NullMarked
public interface ThaumatoriumAccess {

    /** Removes the operation's single queued recipe and clears the matching native selection. */
    void dataEnergistics$removeRecipe(ResourceLocation recipeId);

    /** Debits the recipe's recoverable amounts from native storage and updates the supplied recovery record. */
    void dataEnergistics$recoverDeposits(CompoundTag deposits);
}
