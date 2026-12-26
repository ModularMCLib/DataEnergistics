package com.modularmc.de.common;

import net.neoforged.fml.loading.FMLLoader;

import com.modularmc.de.DataEnergistics;
import com.modularmc.de.config.DataEnergisticsConfigHolder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class CommonProxy {

    private CommonProxy() {}

    public static void init() {
        DataEnergistics.LOGGER.info("Loaded configuration for {}", DataEnergisticsConfigHolder.HOLDER.getConfigId());
        if (DataEnergisticsConfigHolder.INSTANCE.dev.debug) {
            DataEnergistics.LOGGER.info("{} initialized on {} (development={}, data generation={})",
                    DataEnergistics.MOD_NAME, FMLLoader.getCurrent().getDist(), DataEnergistics.isDev(), DataEnergistics.isDataGen());
        }
    }
}
