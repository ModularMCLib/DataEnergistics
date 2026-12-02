package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistration;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceRegistration;
import com.fish_dan_.data_energistics.integration.magic.spectrum.key.SpectrumInkKey;
import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.CrystallarieumPackagedAdapter;
import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumPackagedAdapter;
import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumWorkshop;
import com.fish_dan_.data_energistics.integration.magic.spectrum.supply.SpectrumDigitalSupplyAdapter;

@DataEnergisticsEntrypoint(requiredMods = "spectrum")
public final class SpectrumPlugin implements DataEnergisticsPlugin {

    @Override
    public void register(DataEnergisticsRegistry registry) {
        registry.aeKeyTypes().register(new AeKeyTypeRegistration(SpectrumInkKey.TYPE.getId(), SpectrumInkKey.TYPE,
                SpectrumInkKey.TYPE.getId()));
        var supply = new SpectrumDigitalSupplyAdapter();
        registry.digitalSupplyInterfaces().register(new DigitalSupplyInterfaceRegistration(supply.id(), supply.resources(), supply));
        for (var workshop : SpectrumWorkshop.values()) {
            registry.packagedCrafting().register(new SpectrumPackagedAdapter(workshop));
        }
        registry.packagedCrafting().register(new CrystallarieumPackagedAdapter());
    }
}
