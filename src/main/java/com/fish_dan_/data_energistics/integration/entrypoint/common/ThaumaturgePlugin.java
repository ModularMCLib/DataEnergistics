package com.fish_dan_.data_energistics.integration.entrypoint.common;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistration;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceRegistration;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.EssentiaKey;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeVisKey;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.ArcaneWorkbenchAdapter;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.CrucibleAdapter;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.InfusionMatrixAdapter;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.ThaumatoriumAdapter;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply.ThaumaturgeDigitalSupplyAdapter;

@DataEnergisticsEntrypoint(requiredMods = "thaumaturge")
public final class ThaumaturgePlugin implements DataEnergisticsPlugin {

    @Override
    public void register(DataEnergisticsRegistry registry) {
        registry.aeKeyTypes().register(new AeKeyTypeRegistration(ThaumaturgeVisKey.TYPE.getId(), ThaumaturgeVisKey.TYPE, ThaumaturgeVisKey.TYPE.getId()));
        if (!MOD.THAUMIC_ENERGISTICS_CE.isLoaded()) {
            registry.aeKeyTypes().register(new AeKeyTypeRegistration(EssentiaKey.TYPE.getId(), EssentiaKey.TYPE, EssentiaKey.TYPE.getId()));
        }
        var supply = new ThaumaturgeDigitalSupplyAdapter();
        registry.digitalSupplyInterfaces().register(new DigitalSupplyInterfaceRegistration(supply.id(), supply.resources(), supply));
        registry.packagedCrafting().register(new ArcaneWorkbenchAdapter());
        registry.packagedCrafting().register(new CrucibleAdapter());
        registry.packagedCrafting().register(new ThaumatoriumAdapter());
        registry.packagedCrafting().register(new InfusionMatrixAdapter());
    }
}
