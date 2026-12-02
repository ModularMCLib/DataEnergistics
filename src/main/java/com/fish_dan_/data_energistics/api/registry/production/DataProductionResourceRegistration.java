package com.fish_dan_.data_energistics.api.registry.production;

import appeng.api.stacks.AEKey;

import net.minecraft.resources.ResourceLocation;

/**
 * Declares one AE key that may be referenced by data-production rules.
 *
 * <p>
 * Rule compilation looks up the registered key by ID, keeping optional classes out of the rule parser.
 * </p>
 */
public record DataProductionResourceRegistration(ResourceLocation id, AEKey key) {

    public DataProductionResourceRegistration {
        if (id == null || key == null) {
            throw new IllegalArgumentException("Data-production resource id and key are required");
        }
    }
}
