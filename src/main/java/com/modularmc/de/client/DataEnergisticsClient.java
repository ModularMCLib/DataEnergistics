package com.modularmc.de.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

import com.modularmc.de.DataEnergistics;
import org.jspecify.annotations.NullMarked;

@Mod(value = DataEnergistics.MOD_ID, dist = Dist.CLIENT)
@NullMarked
public final class DataEnergisticsClient {

    public DataEnergisticsClient(IEventBus modBus) {
        ClientProxy.init(modBus);
    }
}
