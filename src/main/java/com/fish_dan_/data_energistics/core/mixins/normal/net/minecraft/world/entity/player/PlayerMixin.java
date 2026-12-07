package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity.player;

import com.fish_dan_.data_energistics.common.combat.survival.PlayerSurvival;
import com.fish_dan_.data_energistics.common.data.DEAttachments;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapPositions;
import com.fish_dan_.data_energistics.common.enchantment.swordqi.SwordQiEnchantment;
import com.fish_dan_.data_energistics.common.weapon.platform.ability.PlatformFlightMining;
import com.fish_dan_.data_energistics.common.weapon.platform.ability.PlatformMotion;
import com.fish_dan_.data_energistics.common.weapon.platform.equipment.protection.EquipmentProtection;
import com.fish_dan_.data_energistics.common.weapon.platform.retention.PlatformInventoryRetention;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameRules.BooleanValue;
import net.minecraft.world.level.GameRules.Key;
import net.minecraft.world.phys.Vec3;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native keep-inventory branches preserve cursed equipment and experience without changing world gamerules. */
@Mixin(Player.class)
abstract class PlayerMixin {

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/CommonHooks;onPlayerAttackTarget(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean dataEnergistics$launchSwordQi(Player player, Entity target, Operation<Boolean> original,
                                                  @Share("swordQiWeapon") LocalRef<@Nullable ItemStack> chargedWeapon) {
        boolean attack = original.call(player, target);
        if (attack) {
            ItemStack weapon = player.getMainHandItem();
            if (!DurabilityConversion.preventsUse(weapon, player, 2) && SwordQiEnchantment.tryLaunch(player, weapon)) chargedWeapon.set(weapon);
        }
        return attack;
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean dataEnergistics$capturePhaseSwapHit(Entity target, DamageSource source, float damage, Operation<Boolean> original,
                                                        @Share("swordQiWeapon") LocalRef<@Nullable ItemStack> chargedWeapon,
                                                        @Share("phaseSwapTarget") LocalRef<@Nullable LivingEntity> swapTarget) {
        Player player = (Player) (Object) this;
        boolean canSwap = chargedWeapon.get() == null && target instanceof LivingEntity && PhaseSwapEnchantment.canSwapOnMelee(player, player.getWeaponItem());
        boolean landed = original.call(target, source, damage);
        if (landed && canSwap && target instanceof LivingEntity living) swapTarget.set(living);
        return landed;
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void dataEnergistics$finishSwordAttack(Entity target, CallbackInfo ci,
                                                   @Share("swordQiWeapon") LocalRef<@Nullable ItemStack> chargedWeapon,
                                                   @Share("phaseSwapTarget") LocalRef<@Nullable LivingEntity> swapTarget) {
        Player player = (Player) (Object) this;
        LivingEntity victim = swapTarget.get();
        if (victim != null) PhaseSwapPositions.trySwap(player, victim);
        // A sword with one point left must still perform its normal melee attack.
        ItemStack weapon = chargedWeapon.get();
        if (weapon != null) {
            player.resetAttackStrengthTicker();
            weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
    }

    @WrapOperation(method = { "dropEquipment", "getBaseExperienceReward" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean dataEnergistics$retainInventory(GameRules rules, Key<BooleanValue> key, Operation<Boolean> original) {
        return (Player) (Object) this instanceof ServerPlayer player && player.getData(DEAttachments.PLATFORM_RETAINED_INVENTORY).retained() || original.call(rules, key);
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$retainMenuItems(ItemStack stack, boolean scatter, boolean includeThrower, CallbackInfoReturnable<@Nullable ItemEntity> cir) {
        if (EquipmentProtection.denyDrop((Player) (Object) this, stack)) {
            cir.setReturnValue(null);
            return;
        }
        if (PlatformInventoryRetention.retainMenuItem((Player) (Object) this, stack)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$inputOnly(Vec3 input, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (!player.hasData(DEAttachments.PLATFORM_MOTION)) return;
        var state = player.getData(DEAttachments.PLATFORM_MOTION);
        if (player.isPassenger()) {
            state.flightVelocity = Vec3.ZERO;
            return;
        }
        if (!state.locked && !(state.flying && player.getAbilities().flying)) {
            state.flightVelocity = Vec3.ZERO;
            return;
        }
        state.permits++;
        try {
            player.setDeltaMovement(PlatformMotion.travelMotion(player, state.input));
            if (player.isLocalPlayer()) {
                player.move(MoverType.SELF, player.getDeltaMovement());
                state.flightVelocity = player.getDeltaMovement();
            }
            // Noclip movement skips vanilla's collision branch and otherwise retains its old grounded flag.
            if (player.noPhysics) player.setOnGround(false);
            player.resetFallDistance();
            player.calculateEntityAnimation(false);
        } finally {
            state.permits--;
        }
        ci.cancel();
    }

    @WrapOperation(method = "getDigSpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean dataEnergistics$miningFatigue(Player player, Holder<MobEffect> effect, Operation<Boolean> original) {
        return !(effect == MobEffects.DIG_SLOWDOWN && PlatformFlightMining.immune(player)) && original.call(player, effect);
    }

    @WrapOperation(method = "getDigSpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double dataEnergistics$miningAttributes(Player player, Holder<Attribute> attribute, Operation<Double> original) {
        double value = original.call(player, attribute);
        return attribute == Attributes.BLOCK_BREAK_SPEED && PlatformFlightMining.immune(player) ? PlatformFlightMining.withoutNegativeModifiers(player.getAttribute(attribute), value) : value;
    }

    @WrapOperation(method = "getDigSpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;getValue()D"))
    private double dataEnergistics$submergedMining(AttributeInstance attribute, Operation<Double> original) {
        double value = original.call(attribute);
        return PlatformFlightMining.immune((Player) (Object) this) ? Math.max(1, value) : value;
    }

    @WrapOperation(method = "getDigSpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onGround()Z"))
    private boolean dataEnergistics$airborneMining(Player player, Operation<Boolean> original) {
        return PlatformFlightMining.immune(player) || original.call(player);
    }

    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private void dataEnergistics$settledHealth(Player target, float health, Operation<Void> original) {
        if (!(target instanceof ServerPlayer player)) {
            original.call(target, health);
            return;
        }
        PlayerSurvival.writeHealth(player, health, true, value -> original.call(target, value));
    }
}
