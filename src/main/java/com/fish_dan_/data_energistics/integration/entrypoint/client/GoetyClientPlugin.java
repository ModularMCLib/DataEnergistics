package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternInfoEntry;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter;
import com.fish_dan_.data_energistics.client.key.GoetyKeyRenderers;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern;
import com.fish_dan_.data_energistics.integration.magic.goety.transfer.GoetyPatternTransfer;

import appeng.api.stacks.GenericStack;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.Polarice3.Goety.common.blocks.ModBlocks;
import org.jspecify.annotations.Nullable;

@DataEnergisticsEntrypoint(clientOnly = true, requiredMods = "goety")
public final class GoetyClientPlugin implements DataEnergisticsClientPlugin, PatternRecipeTransferAdapter {

    @Override
    public void register(DataEnergisticsClientRegistry registry) {
        GoetyKeyRenderers.register();
        registry.registerPatternInfo(new PatternInfoEntry(ModBlocks.BREWING_CAULDRON.get().getName(),
                Component.translatable("button.data_energistics.goety_item_brew.tooltip"),
                GoetyCauldronPattern.BREWING_TYPE, GoetyCauldronPattern.ITEM_BREW));
        registry.registerPatternRecipeTransfer(this);
    }

    @Override
    public @Nullable ResourceLocation recipeId(Object recipe, @Nullable RegistryAccess registries) {
        return GoetyPatternTransfer.recipeId(recipe);
    }

    @Override
    public @Nullable GenericStack output(Object recipe, RegistryAccess registries) {
        return GoetyPatternTransfer.output(recipe, registries);
    }

    @Override
    public @Nullable OrderedRecipe orderedRecipe(Object recipe) {
        return GoetyPatternTransfer.orderedRecipe(recipe);
    }
}
