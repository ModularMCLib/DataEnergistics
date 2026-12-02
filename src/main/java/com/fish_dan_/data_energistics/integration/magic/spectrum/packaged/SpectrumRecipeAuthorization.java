package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import de.dafuqs.spectrum.api.recipe.GatedRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.registries.SpectrumAdvancements;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
final class SpectrumRecipeAuthorization {

    private SpectrumRecipeAuthorization() {}

    static @Nullable CompoundTag authorize(ServerPlayer player, ResourceLocation id) {
        var recipe = recipe(player.serverLevel(), id);
        if (recipe == null || !recipe.canPlayerCraft(player)) return null;
        var proof = new CompoundTag();
        proof.putString("gate", fingerprint(recipe));
        proof.putBoolean("overenchant", unlocked(player, SpectrumAdvancements.OVERENCHANTING));
        return proof;
    }

    static boolean authorized(ServerLevel level, ResourceLocation id, @Nullable CompoundTag proof) {
        var recipe = recipe(level, id);
        return recipe != null && proof != null && fingerprint(recipe).equals(proof.getString("gate"));
    }

    private static @Nullable GatedRecipe<?> recipe(ServerLevel level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        return holder != null && holder.value() instanceof GatedRecipe<?> recipe ? recipe : null;
    }

    private static String fingerprint(GatedRecipe<?> recipe) {
        var tier = recipe instanceof PedestalRecipe pedestal ? pedestal.getTier().getSerializedName() : "";
        return recipe.getRecipeTypeUnlockIdentifier() + "/" + recipe.getRequiredAdvancement().map(ResourceLocation::toString).orElse("") + "/" + tier;
    }

    private static boolean unlocked(ServerPlayer player, ResourceLocation id) {
        var advancement = player.serverLevel().getServer().getAdvancements().get(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}
