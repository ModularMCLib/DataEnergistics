package com.fish_dan_.data_energistics.common.entrypoint;

import com.fish_dan_.data_energistics.api.registry.production.DataProductionResourceRegistration;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.BloodKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.ExperienceKey;

import appeng.api.stacks.AEKey;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

/** Maps the resource IDs accepted by extractor and mimetic production rules to AE keys. */
public final class DataProductionResourceCatalog {

    private static final Object2ObjectMap<ResourceLocation, AEKey> KEYS = new Object2ObjectOpenHashMap<>();

    static {
        KEYS.put(BloodKey.ID, BloodKey.INSTANCE);
        KEYS.put(ExperienceKey.ID, ExperienceKey.INSTANCE);
    }

    private DataProductionResourceCatalog() {}

    public static void register(DataProductionResourceRegistration registration) {
        KEYS.put(registration.id(), registration.key());
    }

    /** Looks up a registered key, returning {@code null} for unavailable optional resources. */
    public static @Nullable AEKey find(ResourceLocation id) {
        return KEYS.get(id);
    }
}
