package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import net.minecraft.resources.ResourceLocation;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import org.jspecify.annotations.NullMarked;

/** Allows packaged queue cleanup and supply interface transfers against the native buffer on the server thread. */
@NullMarked
public interface ThaumatoriumAccess {

    /** Removes the operation's single queued recipe and clears the matching native selection. */
    void dataEnergistics$removeRecipe(ResourceLocation recipeId);

    /** Applies the idle buffer balance after an actual transfer and syncs the block entity. */
    void dataEnergistics$setBufferedEssentia(AspectList aspects);
}
