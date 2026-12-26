package com.modularmc.de.config;

import com.modularmc.de.DataEnergistics;

import dev.toma.configuration.Configuration;
import dev.toma.configuration.config.Config;
import dev.toma.configuration.config.ConfigHolder;
import dev.toma.configuration.config.Configurable;
import dev.toma.configuration.config.format.ConfigFormats;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;

@Config(id = DataEnergistics.MOD_ID, filename = DataEnergistics.MOD_ID + "/" + DataEnergistics.MOD_ID)
@NullMarked
public final class DataEnergisticsConfigHolder {

    @ApiStatus.Internal
    public static final ConfigHolder<DataEnergisticsConfigHolder> HOLDER = Configuration.registerConfig(DataEnergisticsConfigHolder.class, ConfigFormats.YAML);
    public static final DataEnergisticsConfigHolder INSTANCE = HOLDER.getConfigInstance();

    @Configurable
    public DeveloperConfigs dev = new DeveloperConfigs();

    @NullMarked
    public static final class DeveloperConfigs {

        @Configurable
        @Configurable.Comment("Log Data Energistics startup details.")
        public boolean debug = false;
    }
}
