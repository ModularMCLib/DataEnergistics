package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.common.data.DEBlockEntities;

import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import com.leclowndu93150.thaumaturge.api.aspect.AspectCapabilities;
import com.leclowndu93150.thaumaturge.api.aura.VisRelayCapabilities;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ThaumaturgeSupplyCapabilities {

    private ThaumaturgeSupplyCapabilities() {}

    public static void register(RegisterCapabilitiesEvent event) {
        var type = DEBlockEntities.DIGITAL_SUPPLY_INTERFACE.get();
        event.registerBlockEntity(AspectCapabilities.CONTAINER, type,
                (target, side) -> side == null ? new NetworkEssentiaSource(target) : null);
        event.registerBlockEntity(VisRelayCapabilities.SOURCE, type, (target, context) -> new NetworkVisSource(target));
    }
}
