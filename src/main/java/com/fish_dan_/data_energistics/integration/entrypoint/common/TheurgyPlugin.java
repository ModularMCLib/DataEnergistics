package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistration;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceRegistration;
import com.fish_dan_.data_energistics.integration.magic.theurgy.key.MercuryFluxKey;
import com.fish_dan_.data_energistics.integration.magic.theurgy.packaged.TheurgyMachineFamily;
import com.fish_dan_.data_energistics.integration.magic.theurgy.packaged.TheurgyPackagedAdapter;
import com.fish_dan_.data_energistics.integration.magic.theurgy.supply.TheurgyDigitalSupplyAdapter;

@DataEnergisticsEntrypoint(requiredMods = "theurgy")
public final class TheurgyPlugin implements DataEnergisticsPlugin {

    @Override
    public void register(DataEnergisticsRegistry registry) {
        registry.aeKeyTypes().register(new AeKeyTypeRegistration(MercuryFluxKey.ID, MercuryFluxKey.TYPE, MercuryFluxKey.ID));
        var supply = new TheurgyDigitalSupplyAdapter();
        registry.digitalSupplyInterfaces().register(new DigitalSupplyInterfaceRegistration(supply.id(), supply.resources(), supply));
        for (var family : TheurgyMachineFamily.values()) {
            registry.packagedCrafting().register(new TheurgyPackagedAdapter(family));
        }
    }
}
