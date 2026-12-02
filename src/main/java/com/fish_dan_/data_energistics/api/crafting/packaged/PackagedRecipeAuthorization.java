package com.fish_dan_.data_energistics.api.crafting.packaged;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Opt-in for recipes gated by player progression. On the server thread a provider captures an authorization
 * during player configuration, then validates it during dispatch even when the player is offline.
 */
@NullMarked
public interface PackagedRecipeAuthorization {

    /** Returns a new persistable proof for this exact recipe, or null if the player cannot authorize it. */
    @Nullable
    CompoundTag authorize(ServerPlayer player, ResourceLocation recipeId);

    /**
     * Checks a read-only proof against the current recipe. A missing proof is valid when the recipe runs without a
     * player grant.
     */
    boolean authorized(ServerLevel level, ResourceLocation recipeId, @Nullable CompoundTag proof);
}
