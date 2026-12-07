package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.projectile;

import com.fish_dan_.data_energistics.common.combat.damage.IndependentProjectileDamageSource;
import com.fish_dan_.data_energistics.common.enchantment.trident.SkewerEnchantment;
import com.fish_dan_.data_energistics.common.entity.projectile.DataTridentAppearance;
import com.fish_dan_.data_energistics.common.item.trident.DataTridentItem;
import com.fish_dan_.data_energistics.common.item.trident.TridentMobField;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the data trident's base damage before vanilla applies impaling and other enchantment effects.
 */
@Mixin(ThrownTrident.class)
public abstract class ThrownTridentMixin implements DataTridentAppearance {

    @Unique
    private static final EntityDataAccessor<Boolean> DATA_ENERGISTICS_DATA_TRIDENT = SynchedEntityData.defineId(
            ThrownTrident.class, EntityDataSerializers.BOOLEAN);

    @Inject(method = "defineSynchedData", at = @At("RETURN"))
    private void dataEnergistics$defineTextureIdentity(SynchedEntityData.Builder builder, CallbackInfo callback) {
        builder.define(DATA_ENERGISTICS_DATA_TRIDENT, false);
    }

    // Bare <init> selects only the EntityType/Level overload, skipping the two stack-taking throw constructors.
    @Inject(method = "<init>*", at = @At("RETURN"), require = 3)
    private void dataEnergistics$initializeTextureIdentity(CallbackInfo callback) {
        this.dataEnergistics$syncTextureIdentity();
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void dataEnergistics$restoreTextureIdentity(CompoundTag tag, CallbackInfo callback) {
        this.dataEnergistics$syncTextureIdentity();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void dataEnergistics$tickMobField(CallbackInfo callback) {
        TridentMobField.tick((ThrownTrident) (Object) this);
    }

    @Unique
    private void dataEnergistics$syncTextureIdentity() {
        ThrownTrident trident = (ThrownTrident) (Object) this;
        trident.getEntityData().set(DATA_ENERGISTICS_DATA_TRIDENT,
                trident.getWeaponItem().getItem() instanceof DataTridentItem);
    }

    @Override
    public boolean usesDataTridentTexture() {
        return ((ThrownTrident) (Object) this).getEntityData().get(DATA_ENERGISTICS_DATA_TRIDENT);
    }

    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean dataEnergistics$applySkewerHit(Entity target, DamageSource source, float damage, Operation<Boolean> original,
                                                   @Share("continueSkewerFlight") LocalBooleanRef continueFlight) {
        boolean landed = original.call(target, source, damage);
        ThrownTrident trident = (ThrownTrident) (Object) this;
        if (landed && target instanceof LivingEntity living && trident.level() instanceof ServerLevel level && SkewerEnchantment.canTrigger(level, trident.getWeaponItem())) {
            continueFlight.set(true);
            if (living.isAlive()) original.call(target, new IndependentProjectileDamageSource(source), damage);
        }
        return landed;
    }

    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/ThrownTrident;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void dataEnergistics$keepSkewerVelocity(ThrownTrident trident, Vec3 impactVelocity, Operation<Void> original,
                                                    @Share("continueSkewerFlight") LocalBooleanRef continueFlight) {
        original.call(trident, continueFlight.get() ? trident.getDeltaMovement() : impactVelocity);
    }

    // Wrap the enchantment input so other mods can change the vanilla base-damage constant independently.
    @WrapOperation(
                   method = "onHitEntity",
                   at = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float dataEnergistics$dataTridentDamage(ServerLevel level,
                                                    ItemStack weapon,
                                                    Entity target,
                                                    DamageSource damageSource,
                                                    float damage,
                                                    Operation<Float> original) {
        float baseDamage = weapon.getItem() instanceof DataTridentItem ? DataTridentItem.DAMAGE : damage;
        return original.call(level, weapon, target, damageSource, baseDamage);
    }
}
