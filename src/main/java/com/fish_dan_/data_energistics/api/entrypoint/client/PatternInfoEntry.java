package com.fish_dan_.data_energistics.api.entrypoint.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.Nullable;

/** A processing editor choice that sets a recipe type and ID supported by the server-side encoder. */
public record PatternInfoEntry(Component name, @Nullable Component tooltip, ResourceLocation recipeType, ResourceLocation recipeId) {}
