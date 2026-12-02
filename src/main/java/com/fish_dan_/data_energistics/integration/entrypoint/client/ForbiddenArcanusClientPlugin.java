package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter;
import com.fish_dan_.data_energistics.client.key.ForbiddenArcanusKeyRenderers;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

import com.stal111.forbidden_arcanus.common.block.entity.forge.ritual.Ritual;
import com.stal111.forbidden_arcanus.core.registry.FARegistries;
import org.jspecify.annotations.Nullable;

/** Resolves viewer rituals from their native registry; loaded only when Forbidden Arcanus is present. */
@DataEnergisticsEntrypoint(clientOnly = true, requiredMods = "forbidden_arcanus")
public final class ForbiddenArcanusClientPlugin implements DataEnergisticsClientPlugin, PatternRecipeTransferAdapter {

    @Override
    public void register(DataEnergisticsClientRegistry registry) {
        ForbiddenArcanusKeyRenderers.register();
        registry.registerPatternRecipeTransfer(this);
    }

    @Override
    public @Nullable ResourceLocation recipeId(Object recipe, @Nullable RegistryAccess registries) {
        if (registries == null || !(recipe instanceof Ritual ritual)) return null;
        return registries.registryOrThrow(FARegistries.RITUAL).getKey(ritual);
    }
}
