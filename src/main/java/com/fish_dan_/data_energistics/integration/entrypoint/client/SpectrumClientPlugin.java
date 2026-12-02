package com.fish_dan_.data_energistics.integration.entrypoint.client;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.client.DataEnergisticsClientRegistry;
import com.fish_dan_.data_energistics.client.key.ItemModelKeyRenderer;
import com.fish_dan_.data_energistics.integration.magic.spectrum.key.SpectrumInkKey;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEItemKey;

import de.dafuqs.spectrum.registries.SpectrumItems;

@DataEnergisticsEntrypoint(clientOnly = true, requiredMods = "spectrum")
public final class SpectrumClientPlugin implements DataEnergisticsClientPlugin {

    @Override
    public void register(DataEnergisticsClientRegistry registry) {
        AEKeyRendering.register(SpectrumInkKey.TYPE, SpectrumInkKey.class,
                new ItemModelKeyRenderer<>(AEItemKey.of(SpectrumItems.INK_FLASK.get())));
    }
}
