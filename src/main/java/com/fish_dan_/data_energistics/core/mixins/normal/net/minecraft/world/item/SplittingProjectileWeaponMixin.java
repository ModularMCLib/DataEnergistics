package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapEnchantment;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileWeaponItem.class)
public abstract class SplittingProjectileWeaponMixin {

    @Shadow
    protected abstract Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit);

    @WrapOperation(method = "shoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean dataEnergistics$prepareProjectile(ServerLevel level, Entity projectile, Operation<Boolean> original,
                                                      @Local Projectile shot,
                                                      @Local(argsOnly = true, ordinal = 0) LivingEntity shooter,
                                                      @Local(argsOnly = true) ItemStack weapon, @Local(argsOnly = true) boolean isCrit,
                                                      @Local(ordinal = 1) ItemStack ammo) {
        PhaseSwapEnchantment.onProjectileFired(level, shot, weapon);
        boolean spawned = original.call(level, projectile);
        if (spawned && shot instanceof AbstractArrow arrow) {
            SplittingEnchantment.spawnCopies(level, shooter, weapon, arrow, ammo,
                    copyAmmo -> this.createProjectile(level, shooter, weapon, copyAmmo, isCrit));
        }
        return spawned;
    }
}
