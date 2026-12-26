package com.modularmc.de.config;

import com.modularmc.de.DataEnergistics;

import dev.toma.configuration.Configuration;
import dev.toma.configuration.config.Config;
import dev.toma.configuration.config.ConfigHolder;
import dev.toma.configuration.config.Configurable;
import dev.toma.configuration.config.format.ConfigFormats;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;

@Config(id = DataEnergistics.MOD_ID, unifiedfolder = true)
@NullMarked
public final class DEConfigHolder {

    @ApiStatus.Internal
    public static final ConfigHolder<DEConfigHolder> HOLDER = Configuration.registerConfig(DEConfigHolder.class, ConfigFormats.YAML);
    public static final DEConfigHolder INSTANCE = HOLDER.getConfigInstance();

    @Configurable
    public DeveloperConfigs dev = new DeveloperConfigs();

    @NullMarked
    public static final class DeveloperConfigs {

        @Configurable
        @Configurable.Comment("Log Data Energistics startup details.")
        public boolean debug = false;
    }
}
