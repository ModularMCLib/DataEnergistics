package com.fish_dan_.data_energistics.integration.magic.thaumaturge.key;

import com.fish_dan_.data_energistics.Data_Energistics.MOD;

import appeng.api.stacks.AEKey;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Selects the single essentia identity used throughout the active AE installation. */
@NullMarked
public final class ThaumaturgeEssentiaKeys {

    private ThaumaturgeEssentiaKeys() {}

    public static @Nullable AEKey of(Holder<IAspect> aspect) {
        return aspect.unwrapKey().map(ThaumaturgeEssentiaKeys::of).orElse(null);
    }

    public static AEKey of(ResourceKey<IAspect> aspect) {
        return MOD.THAUMIC_ENERGISTICS_CE.isLoaded() ? CeKeys.of(aspect.location()) : EssentiaKey.of(aspect.location());
    }

    public static boolean isEssentia(AEKey key) {
        return key instanceof EssentiaKey || MOD.THAUMIC_ENERGISTICS_CE.isLoaded() && CeKeys.matches(key);
    }

    private static final class CeKeys {

        static AEKey of(ResourceLocation id) {
            return AEssentiaKey.of(id);
        }

        static boolean matches(AEKey key) {
            return key instanceof AEssentiaKey;
        }
    }
}
