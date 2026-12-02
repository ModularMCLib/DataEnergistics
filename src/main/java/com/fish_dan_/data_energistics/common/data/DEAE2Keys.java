package com.fish_dan_.data_energistics.common.data;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.AeKeyTypeRegistration;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.BloodKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DataFlowKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DataKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DigitalBiologicalResourceKeyType;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.DigitalizationKeyType;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.EchoKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.ExperienceKey;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.ManifestBinaryKeyType;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.StellarFluxKey;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;

import net.neoforged.neoforge.registries.IRegistryExtension;
import net.neoforged.neoforge.registries.RegisterEvent;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;

/**
 * Owns the complete catalog of custom AE keys and key types supplied by Data Energistics.
 */
public final class DEAE2Keys {

    private static final ObjectList<AEKeyType> BUILTIN_TYPES = ObjectList.of(
            DigitalizationKeyType.TYPE,
            ManifestBinaryKeyType.TYPE,
            DigitalBiologicalResourceKeyType.TYPE);
    private static final ObjectList<AEKeyType> REGISTERED_TYPES = new ObjectArrayList<>(BUILTIN_TYPES);
    private static final ObjectList<AEKeyType> REGISTERED_VIEW = ObjectLists.unmodifiable(REGISTERED_TYPES);
    private static final ObjectList<AEKey> KEYS = ObjectList.of(
            DataFlowKey.of(),
            DataKey.of(),
            EchoKey.of(),
            StellarFluxKey.of(),
            BloodKey.of(),
            ExperienceKey.of());

    private DEAE2Keys() {}

    public static void registerType(AeKeyTypeRegistration registration) {
        REGISTERED_TYPES.add(registration.keyType());
    }

    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(AEKeyType.REGISTRY_KEY)) {
            return;
        }
        for (AEKeyType type : REGISTERED_TYPES) {
            event.register(AEKeyType.REGISTRY_KEY, type.getId(), () -> type);
        }
        IRegistryExtension<?> registry = event.getRegistry();
        registry.addAlias(DataFlowKey.ID, DigitalizationKeyType.TYPE.getId());
        registry.addAlias(EchoKey.ID, DigitalizationKeyType.TYPE.getId());
        registry.addAlias(StellarFluxKey.ID, DigitalizationKeyType.TYPE.getId());
        registry.addAlias(DataKey.ID, ManifestBinaryKeyType.TYPE.getId());
    }

    /**
     * Returns the ordered key-type catalog used for registration and generic integration hooks.
     */
    public static ObjectList<AEKeyType> types() {
        return REGISTERED_VIEW;
    }

    /**
     * Returns every singleton key supplied by this mod in stable display order.
     */
    public static ObjectList<AEKey> keys() {
        return KEYS;
    }

    /**
     * Identifies whether a type belongs to this mod's custom resource catalog.
     */
    public static boolean isCustomType(AEKeyType type) {
        return REGISTERED_TYPES.contains(type);
    }

    /**
     * Identifies whether a key belongs to this mod's custom resource catalog.
     */
    public static boolean isCustomKey(AEKey key) {
        return REGISTERED_TYPES.contains(key.getType());
    }
}
