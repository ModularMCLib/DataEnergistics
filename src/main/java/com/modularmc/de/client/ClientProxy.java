package com.modularmc.de.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import com.modularmc.de.DataEnergistics;
import com.modularmc.de.config.DataEnergisticsConfigHolder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ClientProxy {

    private ClientProxy() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ClientProxy::clientSetup);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        if (DataEnergisticsConfigHolder.INSTANCE.dev.debug) {
            DataEnergistics.LOGGER.info("{} client setup complete", DataEnergistics.MOD_NAME);
        }
    }
}
