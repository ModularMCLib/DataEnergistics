package com.fish_dan_.data_energistics.integration.entrypoint.client.jei;

import com.fish_dan_.data_energistics.api.entrypoint.jei.DataEnergisticsJeiEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.jei.DataEnergisticsJeiPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.jei.DataEnergisticsJeiRegistry;
import com.fish_dan_.data_energistics.api.entrypoint.jei.JeiRecipeTransferHandlerFactory;
import com.fish_dan_.data_energistics.integration.entrypoint.PluginDiscovery;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeTransferRegistration;

/** Forwards extension registration to the active JEI transfer registry. */
public record JeiPluginRegistry(IRecipeTransferRegistration registry) implements DataEnergisticsJeiRegistry {

    public static void registerPlugins(IRecipeTransferRegistration registry) {
        var sink = new JeiPluginRegistry(registry);
        PluginDiscovery.register(DataEnergisticsJeiEntrypoint.class, DataEnergisticsJeiPlugin.class, plugin -> plugin.register(sink));
    }

    @Override
    public <T extends AbstractContainerMenu, R> void registerRecipeTransferHandler(ResourceLocation registrationId, Class<T> menuClass,
                                                                                   MenuType<T> menuType, RecipeType<R> recipeType,
                                                                                   JeiRecipeTransferHandlerFactory<T, R> factory) {
        registry.addRecipeTransferHandler(factory.create(registry.getTransferHelper()), recipeType);
    }
}
