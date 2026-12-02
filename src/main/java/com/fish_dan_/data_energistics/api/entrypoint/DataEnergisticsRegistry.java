package com.fish_dan_.data_energistics.api.entrypoint;

import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceRegistry;
import com.fish_dan_.data_energistics.api.registry.dynamic.DynamicCraftingOutputRegistry;
import com.fish_dan_.data_energistics.api.registry.machine.CraftingMachineRegistry;
import com.fish_dan_.data_energistics.api.registry.matching.RecipeMatchingRegistry;
import com.fish_dan_.data_energistics.api.registry.packaged.PackagedCraftingRegistry;
import com.fish_dan_.data_energistics.api.registry.production.DataProductionResourceRegistry;
import com.fish_dan_.data_energistics.api.registry.provider.PatternProviderRegistry;
import com.fish_dan_.data_energistics.api.registry.recipe.TrinityPatternRecipeIdRegistry;
import com.fish_dan_.data_energistics.api.registry.reusable.ReusableInputRegistry;
import com.fish_dan_.data_energistics.api.registry.search.TrinityPatternSearchRegistry;
import com.fish_dan_.data_energistics.api.registry.terminal.UniversalTerminalRegistry;
import com.fish_dan_.data_energistics.api.registry.tower.energy.TowerEnergyIntegrationRegistry;
import com.fish_dan_.data_energistics.api.registry.virtual.VirtualCraftingRegistry;

/**
 * Registration surface passed to a common Data Energistics plugin.
 *
 * <p>
 * Each facet writes to the registry owned by its feature. Call these facets during the plugin's
 * registration callback. Registration errors are reported during mod loading.
 * </p>
 */
public interface DataEnergisticsRegistry {

    /** Returns the AE2 key-type registration facet. */
    AeKeyTypeRegistry aeKeyTypes();

    /** Returns the resource-key facet for extractor and mimetic production rules. */
    DataProductionResourceRegistry dataProductionResources();

    /** Returns the Digital Supply Interface adapter facet. */
    DigitalSupplyInterfaceRegistry digitalSupplyInterfaces();

    /** Returns the registration facet for global recipe matching rules. */
    RecipeMatchingRegistry recipeMatching();

    /** Registers physical packaged machine automation independently of global matching rules. */
    PackagedCraftingRegistry packagedCrafting();

    /** Returns the energy adapter registry. */
    TowerEnergyIntegrationRegistry towerEnergyIntegrations();

    /**
     * @return universal-terminal declaration facet
     */
    UniversalTerminalRegistry universalTerminals();

    /**
     * @return pattern-provider lifecycle declaration facet
     */
    PatternProviderRegistry patternProviders();

    /**
     * Returns the capacity and pattern-upload registration facet.
     */
    CraftingMachineRegistry craftingMachines();

    /**
     * @return adaptive pattern-provider definition facet
     */
    AdaptivePatternProviderRegistry adaptivePatternProviders();

    /**
     * @return Trinity pattern recipe-ID resolver facet
     */
    TrinityPatternRecipeIdRegistry trinityPatternRecipes();

    /**
     * @return Trinity pattern search contribution facet
     */
    TrinityPatternSearchRegistry trinityPatternSearch();

    /**
     * @return virtual crafting output declaration facet
     */
    VirtualCraftingRegistry virtualCrafting();

    /**
     * @return dynamic physical crafting-output declaration facet
     */
    DynamicCraftingOutputRegistry dynamicCraftingOutputs();

    /** Returns the reusable-input registry. */
    ReusableInputRegistry reusableInputs();
}
