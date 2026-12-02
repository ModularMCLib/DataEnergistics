package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.machine.upload.PatternUploadWorkstationRegistration;
import com.fish_dan_.data_energistics.integration.magic.occultism.packaged.OccultismRitualAdapter;
import com.fish_dan_.data_energistics.integration.magic.occultism.packaged.SpiritFireAdapter;

@DataEnergisticsEntrypoint(requiredMods = "occultism")
public final class OccultismPlugin implements DataEnergisticsPlugin {

    @Override
    public void register(DataEnergisticsRegistry registry) {
        registry.packagedCrafting().register(new SpiritFireAdapter());
        var ritual = new OccultismRitualAdapter();
        registry.packagedCrafting().register(ritual);
        registry.craftingMachines().registerPatternUploadWorkstation(PatternUploadWorkstationRegistration.blockEntity(
                Data_Energistics.id("occultism_ritual_upload"),
                Data_Energistics.id("occultism:golden_sacrificial_bowl"), ritual));
    }
}
