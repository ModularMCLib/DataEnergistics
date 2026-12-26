package com.modularmc.de.api;

import com.modularmc.de.DataEnergistics;

import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class DataEnergisticsAPI {

    private static @Nullable DataEnergistics instance;

    private DataEnergisticsAPI() {}

    @ApiStatus.Internal
    public static void initialize(DataEnergistics mod) {
        instance = mod;
    }

    /** Returns the entrypoint instance once NeoForge has constructed it. */
    public static @Nullable DataEnergistics getInstance() {
        return instance;
    }
}
