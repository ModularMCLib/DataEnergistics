package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceRegistry;
import com.fish_dan_.data_energistics.api.registry.dynamic.DynamicCraftingOutputRegistry;
import com.fish_dan_.data_energistics.api.registry.machine.CraftingMachineRegistry;
import com.fish_dan_.data_energistics.api.registry.machine.capacity.CraftingMachineCapacityRegistration;
import com.fish_dan_.data_energistics.api.registry.machine.upload.PatternUploadWorkstationRegistration;
import com.fish_dan_.data_energistics.api.registry.matching.RecipeMatchingRegistry;
import com.fish_dan_.data_energistics.api.registry.packaged.PackagedCraftingRegistry;
import com.fish_dan_.data_energistics.api.registry.production.DataProductionResourceRegistry;
import com.fish_dan_.data_energistics.api.registry.provider.PatternProviderRegistry;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderRuntimeRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.definition.PatternProviderWorkstationSourceRegistration;
import com.fish_dan_.data_energistics.api.registry.provider.menu.PatternProviderMenuRegistration;
import com.fish_dan_.data_energistics.api.registry.recipe.TrinityPatternRecipeIdRegistry;
import com.fish_dan_.data_energistics.api.registry.reusable.ReusableInputRegistry;
import com.fish_dan_.data_energistics.api.registry.search.TrinityPatternSearchRegistry;
import com.fish_dan_.data_energistics.api.registry.terminal.UniversalTerminalRegistry;
import com.fish_dan_.data_energistics.api.registry.tower.energy.TowerEnergyIntegrationRegistry;
import com.fish_dan_.data_energistics.api.registry.virtual.VirtualCraftingRegistry;
import com.fish_dan_.data_energistics.common.blockentity.digitalsupply.DigitalSupplyInterfaceBlockEntity;
import com.fish_dan_.data_energistics.common.blockentity.tower.energy.registry.TowerEnergyEndpointIntegrationRegistry;
import com.fish_dan_.data_energistics.common.crafting.dynamic.DynamicCraftingOutputAdapters;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedRecipeCatalog;
import com.fish_dan_.data_energistics.common.crafting.pattern.matching.RecipeIngredientTags;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.rules.FrozenReusableInputRules;
import com.fish_dan_.data_energistics.common.crafting.virtual.VirtualCraftingOutputAdapters;
import com.fish_dan_.data_energistics.common.data.DEAE2Keys;
import com.fish_dan_.data_energistics.common.entrypoint.DataProductionResourceCatalog;
import com.fish_dan_.data_energistics.common.entrypoint.machine.CraftingMachineCapacityAdapters;
import com.fish_dan_.data_energistics.common.entrypoint.machine.PatternUploadWorkstationAdapters;
import com.fish_dan_.data_energistics.common.entrypoint.provider.LivePatternProviderBindingRegistry;
import com.fish_dan_.data_energistics.common.gui.trinity.pattern.aggregate.TrinityAggregatePatternSearchIndex;
import com.fish_dan_.data_energistics.common.menu.patternprovider.registration.PatternProviderMenus;
import com.fish_dan_.data_energistics.common.terminal.UniversalTerminalData;
import com.fish_dan_.data_energistics.common.trinity.TrinityPatternRecipeIdResolvers;
import com.fish_dan_.data_energistics.integration.ae.ae2.patternprovider.adaptive.AdaptivePatternProviderResolver;
import com.fish_dan_.data_energistics.integration.entrypoint.PluginDiscovery;

/** Routes common plugin declarations to the registry used by each feature. */
public final class CommonPluginRegistry implements DataEnergisticsRegistry, PatternProviderRegistry, CraftingMachineRegistry {

    private CommonPluginRegistry() {}

    /** Called during mod construction, before AE2 registers key types and opens provider menus. */
    public static void registerPlugins() {
        var registry = new CommonPluginRegistry();
        PluginDiscovery.register(false, DataEnergisticsPlugin.class, plugin -> plugin.register(registry));
    }

    @Override
    public AeKeyTypeRegistry aeKeyTypes() {
        return DEAE2Keys::registerType;
    }

    @Override
    public DataProductionResourceRegistry dataProductionResources() {
        return DataProductionResourceCatalog::register;
    }

    @Override
    public DigitalSupplyInterfaceRegistry digitalSupplyInterfaces() {
        return DigitalSupplyInterfaceBlockEntity::register;
    }

    @Override
    public RecipeMatchingRegistry recipeMatching() {
        return RecipeIngredientTags::register;
    }

    @Override
    public PackagedCraftingRegistry packagedCrafting() {
        return PackagedRecipeCatalog::register;
    }

    @Override
    public TowerEnergyIntegrationRegistry towerEnergyIntegrations() {
        return TowerEnergyEndpointIntegrationRegistry::register;
    }

    @Override
    public UniversalTerminalRegistry universalTerminals() {
        return UniversalTerminalData::register;
    }

    @Override
    public PatternProviderRegistry patternProviders() {
        return this;
    }

    @Override
    public CraftingMachineRegistry craftingMachines() {
        return this;
    }

    @Override
    public AdaptivePatternProviderRegistry adaptivePatternProviders() {
        return AdaptivePatternProviderResolver::register;
    }

    @Override
    public TrinityPatternRecipeIdRegistry trinityPatternRecipes() {
        return TrinityPatternRecipeIdResolvers::register;
    }

    @Override
    public TrinityPatternSearchRegistry trinityPatternSearch() {
        return TrinityAggregatePatternSearchIndex::register;
    }

    @Override
    public VirtualCraftingRegistry virtualCrafting() {
        return VirtualCraftingOutputAdapters::register;
    }

    @Override
    public DynamicCraftingOutputRegistry dynamicCraftingOutputs() {
        return DynamicCraftingOutputAdapters::register;
    }

    @Override
    public ReusableInputRegistry reusableInputs() {
        return FrozenReusableInputRules::register;
    }

    @Override
    public void register(PatternProviderRegistration registration) {
        LivePatternProviderBindingRegistry.register(registration);
    }

    @Override
    public void registerRuntime(PatternProviderRuntimeRegistration<?> registration) {
        LivePatternProviderBindingRegistry.registerRuntime(registration);
    }

    @Override
    public void registerMenu(PatternProviderMenuRegistration<?> registration) {
        PatternProviderMenus.register(registration);
    }

    @Override
    public void registerWorkstationSource(PatternProviderWorkstationSourceRegistration registration) {
        LivePatternProviderBindingRegistry.registerWorkstationSource(registration);
    }

    @Override
    public void registerCapacity(CraftingMachineCapacityRegistration registration) {
        CraftingMachineCapacityAdapters.register(registration);
    }

    @Override
    public void registerPatternUploadWorkstation(PatternUploadWorkstationRegistration registration) {
        PatternUploadWorkstationAdapters.register(registration);
    }
}
