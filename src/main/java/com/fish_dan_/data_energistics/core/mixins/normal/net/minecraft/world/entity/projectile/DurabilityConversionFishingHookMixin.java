package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.projectile;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingHook.class)
public abstract class DurabilityConversionFishingHookMixin {

    @Shadow
    private @Nullable Entity hookedIn;

    @Shadow
    private int nibble;

    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$requireReelEnergy(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        FishingHook hook = (FishingHook) (Object) this;
        if (!DurabilityConversion.isActive(rod)) return;
        int wear = hook.onGround() ? 2 : hookedIn != null ? (hookedIn instanceof ItemEntity ? 3 : 5) : nibble > 0 ? 1 : 0;
        if (DurabilityConversion.preventsUse(rod, hook.getPlayerOwner(), wear)) cir.setReturnValue(0);
    }
}
