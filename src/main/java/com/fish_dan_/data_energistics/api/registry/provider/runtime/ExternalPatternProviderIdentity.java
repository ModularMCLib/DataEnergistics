package com.fish_dan_.data_energistics.api.registry.provider.runtime;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;

/**
 * Public location-independent identity supplied by an external pattern-provider integration.
 *
 * <p>
 * The type identifies the provider family. Canonical fields identify one live provider within
 * that family and must remain ordered and deterministic across server restarts.
 * </p>
 *
 * @param type            stable external provider family identifier
 * @param canonicalFields ordered deterministic identity fields for one live provider
 */
public record ExternalPatternProviderIdentity(
                                              ResourceLocation type,
                                              ObjectList<String> canonicalFields) {

    /** Returns an immutable FastUtil view of canonical identity fields. */
    public ObjectList<String> canonicalFieldsFast() {
        return ObjectLists.unmodifiable(new ObjectArrayList<>(canonicalFields));
    }

    /**
     * Freezes the canonical field list.
     */
    public ExternalPatternProviderIdentity {
        canonicalFields = new ObjectImmutableList<>(canonicalFields);
    }
}
