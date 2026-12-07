package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ProjectileWeaponItem.class)
public abstract class DurabilityConversionProjectileWeaponMixin {

    @Shadow
    protected abstract int getDurabilityUse(ItemStack projectile);

    @WrapOperation(method = "shoot", at = @At(value = "INVOKE", target = "Ljava/util/List;get(I)Ljava/lang/Object;"))
    private Object dataEnergistics$requireShotEnergy(List<?> projectiles, int index, Operation<Object> original,
                                                    @Local(argsOnly = true, ordinal = 0) LivingEntity shooter,
                                                    @Local(argsOnly = true) ItemStack weapon) {
        ItemStack projectile = (ItemStack) original.call(projectiles, index);
        if (!projectile.isEmpty() && DurabilityConversion.isActive(weapon)
                && DurabilityConversion.preventsUse(weapon, shooter, getDurabilityUse(projectile))) return ItemStack.EMPTY;
        return projectile;
    }
}
