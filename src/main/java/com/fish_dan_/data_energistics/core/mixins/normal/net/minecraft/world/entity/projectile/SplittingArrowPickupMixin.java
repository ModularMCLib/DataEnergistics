package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.projectile;

import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public abstract class SplittingArrowPickupMixin {

    // Deflections can assign a player owner, which normally makes a disallowed arrow collectible.
    @Inject(method = "setOwner", at = @At("RETURN"))
    private void dataEnergistics$keepSplitArrowUncollectible(@Nullable Entity owner, CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (arrow.getTags().contains(SplittingEnchantment.SPLIT_ARROW_TAG)) {
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        }
    }
}
