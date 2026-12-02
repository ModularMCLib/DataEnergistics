package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternInfoEntry;
import com.fish_dan_.data_energistics.api.entrypoint.client.PatternRecipeTransferAdapter;
import com.fish_dan_.data_energistics.api.registry.adaptive.client.AdaptivePatternProviderToolbarRegistry;
import com.fish_dan_.data_energistics.api.registry.provider.client.PatternProviderScreenRegistry;
import com.fish_dan_.data_energistics.client.screen.machine.AdaptivePatternProviderScreen;
import com.fish_dan_.data_energistics.client.screen.patternencoding.PatternInfoMenu;
import com.fish_dan_.data_energistics.client.screen.patternprovider.PatternProviderScreens;
import com.fish_dan_.data_energistics.integration.entrypoint.PluginDiscovery;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.PatternRecipeTransfer;

import org.jspecify.annotations.NullMarked;

/** Routes client plugin declarations to the code that uses them. */
@NullMarked
public final class ClientPluginRegistry implements DataEnergisticsClientRegistry {

    private ClientPluginRegistry() {}

    /** Invoked during queued client setup before screens can open. */
    public static void registerPlugins() {
        var registry = new ClientPluginRegistry();
        PluginDiscovery.register(true, DataEnergisticsClientPlugin.class, plugin -> plugin.register(registry));
    }

    @Override
    public AdaptivePatternProviderToolbarRegistry adaptivePatternProviderToolbar() {
        return AdaptivePatternProviderScreen::registerToolbarButton;
    }

    @Override
    public PatternProviderScreenRegistry patternProviderScreens() {
        return PatternProviderScreens::register;
    }

    @Override
    public void registerPatternRecipeTransfer(PatternRecipeTransferAdapter adapter) {
        PatternRecipeTransfer.register(adapter);
    }

    @Override
    public void registerPatternInfo(PatternInfoEntry entry) {
        PatternInfoMenu.register(entry);
    }
}
