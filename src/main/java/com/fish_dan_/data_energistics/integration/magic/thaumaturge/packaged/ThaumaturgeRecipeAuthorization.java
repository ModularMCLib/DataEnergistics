package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedRecipeAuthorization;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedDispatchState;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGated;
import com.mojang.authlib.GameProfile;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Shared authorization for Thaumaturge machines that act on a configured recipe. */
@NullMarked
abstract class ThaumaturgeRecipeAuthorization implements PackagedRecipeAuthorization {

    private static final GameProfile AUTOMATION = new GameProfile(
            UUID.nameUUIDFromBytes("data_energistics:thaumaturge".getBytes(StandardCharsets.UTF_8)), "[DEThaumaturge]");

    @Override
    public @Nullable CompoundTag authorize(ServerPlayer player, ResourceLocation recipeId) {
        var holder = player.serverLevel().getRecipeManager().byKey(recipeId).orElse(null);
        if (holder == null || !(holder.value() instanceof ResearchGated recipe) || recipe.researchGate().isEmpty() || !recipe.doesPassGate(player)) {
            return null;
        }
        var proof = new CompoundTag();
        proof.putUUID("player", player.getUUID());
        proof.putString("name", player.getGameProfile().getName());
        proof.put("research", gateTag(recipe));
        return proof;
    }

    @Override
    public boolean authorized(ServerLevel level, ResourceLocation recipeId, @Nullable CompoundTag proof) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        return holder != null && holder.value() instanceof ResearchGated recipe && (recipe.researchGate().isEmpty() || valid(recipe, proof));
    }

    static @Nullable ServerPlayer actor(PackagedMachineOperation operation, RecipeHolder<?> holder) {
        var recipe = (ResearchGated) holder.value();
        var level = operation.level();
        if (recipe.researchGate().isEmpty()) return FakePlayerFactory.get(level, AUTOMATION);
        var proof = operation.progress().getCompound(PackagedDispatchState.RECIPE_AUTHORIZATION);
        if (!valid(recipe, proof)) return null;
        var id = proof.getUUID("player");
        var online = level.getServer().getPlayerList().getPlayer(id);
        return online != null && online.serverLevel() == level ? online : FakePlayerFactory.get(level, new GameProfile(id, proof.getString("name")));
    }

    private static boolean valid(ResearchGated recipe, @Nullable CompoundTag proof) {
        return proof != null && proof.hasUUID("player") && !proof.getString("name").isEmpty() && gateTag(recipe).equals(proof.get("research"));
    }

    private static CompoundTag gateTag(ResearchGated recipe) {
        var tag = new CompoundTag();
        recipe.researchGate().ifPresent(gate -> tag.put("gate", ResearchGate.CODEC.encodeStart(NbtOps.INSTANCE, gate).getOrThrow()));
        return tag;
    }
}
