package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.client.key.ThaumaturgeKeyRenderers;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.transfer.ThaumaturgePatternTransfer;

@DataEnergisticsEntrypoint(clientOnly = true, requiredMods = "thaumaturge")
public final class ThaumaturgeClientPlugin implements DataEnergisticsClientPlugin {

    @Override
    public void register(DataEnergisticsClientRegistry registry) {
        ThaumaturgeKeyRenderers.register();
        registry.registerPatternRecipeTransfer(new ThaumaturgePatternTransfer());
    }
}
