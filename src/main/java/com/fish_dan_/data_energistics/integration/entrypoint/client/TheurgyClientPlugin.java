package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.client.key.ItemModelKeyRenderer;
import com.fish_dan_.data_energistics.integration.magic.theurgy.key.MercuryFluxKey;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEItemKey;

import com.klikli_dev.theurgy.registry.ItemRegistry;

@DataEnergisticsEntrypoint(clientOnly = true, requiredMods = "theurgy")
public final class TheurgyClientPlugin implements DataEnergisticsClientPlugin {

    @Override
    public void register(DataEnergisticsClientRegistry registry) {
        AEKeyRendering.register(MercuryFluxKey.TYPE, MercuryFluxKey.class,
                new ItemModelKeyRenderer<>(AEItemKey.of(ItemRegistry.MERCURY_SHARD.get())));
    }
}
