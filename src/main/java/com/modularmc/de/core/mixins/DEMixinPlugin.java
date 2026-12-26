package com.modularmc.de.core.mixins;

import com.modularmc.de.core.config.DEEarlyConfig;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

/** Applies Data Energistics' user switches during Mixin preparation. */
@NullMarked
public final class DEMixinPlugin implements IMixinConfigPlugin {

    private final DEEarlyConfig config = DEEarlyConfig.load();

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return config.isEnabled(mixinClassName);
    }
}
