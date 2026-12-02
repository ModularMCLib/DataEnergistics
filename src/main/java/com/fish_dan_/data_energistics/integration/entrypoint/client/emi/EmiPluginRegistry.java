package com.fish_dan_.data_energistics.integration.entrypoint.client.emi;

import com.fish_dan_.data_energistics.api.entrypoint.emi.DataEnergisticsEmiEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.emi.DataEnergisticsEmiPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.emi.DataEnergisticsEmiRegistry;
import com.fish_dan_.data_energistics.integration.entrypoint.PluginDiscovery;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;

/** Forwards extension registration to the active EMI cycle. */
public record EmiPluginRegistry(EmiRegistry registry) implements DataEnergisticsEmiRegistry {

    public static void registerPlugins(EmiRegistry registry) {
        var sink = new EmiPluginRegistry(registry);
        PluginDiscovery.register(DataEnergisticsEmiEntrypoint.class, DataEnergisticsEmiPlugin.class, plugin -> plugin.register(sink));
    }

    @Override
    public <T extends AbstractContainerMenu> void registerRecipeHandler(ResourceLocation registrationId, MenuType<T> menuType, EmiRecipeHandler<T> handler) {
        registry.addRecipeHandler(menuType, handler);
    }
}
