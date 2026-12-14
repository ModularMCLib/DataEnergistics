package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.item;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class DurabilityConversionItemStackMixin {

    @WrapOperation(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"))
    private int dataEnergistics$spendEnergy(ServerLevel level, ItemStack stack, int wear, Operation<Integer> original) {
        int actualWear = original.call(level, stack, wear);
        return CraftingToolWear.isReadingWear(stack) ? actualWear : DurabilityConversion.replaceWear(stack, actualWear);
    }

    @Inject(method = "copy", at = @At("RETURN"))
    private void dataEnergistics$trackCraftingCopy(CallbackInfoReturnable<ItemStack> cir) {
        CraftingToolWear.copyToolTrace((ItemStack) (Object) this, cir.getReturnValue());
    }

    @Inject(method = "setDamageValue", at = @At("HEAD"))
    private void dataEnergistics$trackCraftingDamage(int damage, CallbackInfo ci) {
        CraftingToolWear.recordDamage((ItemStack) (Object) this, damage);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$requireEnergy(Level level, Player user, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        boolean blocked = stack.getItem() instanceof CrossbowItem ? DurabilityConversion.preventsUse(stack, user, () -> dataEnergistics$crossbowWear(stack)) : DurabilityConversion.preventsUse(stack, user, 1);
        if (blocked) cir.setReturnValue(InteractionResultHolder.fail(stack));
    }

    @Unique
    private static int dataEnergistics$crossbowWear(ItemStack stack) {
        var projectiles = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        int wear = 0;
        for (ItemStack ammo : projectiles.getItems()) {
            wear += ammo.is(Items.FIREWORK_ROCKET) ? 3 : 1;
        }
        return Math.max(1, wear);
    }

    @Inject(method = { "useOn", "onItemUseFirst" }, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$requireBlockUseEnergy(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (DurabilityConversion.preventsUse((ItemStack) (Object) this, context.getPlayer(), 1)) {
            // Let the block and the other hand handle the interaction when the tool is inactive.
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$requireReleaseEnergy(Level level, LivingEntity user, int timeLeft, CallbackInfo ci) {
        if (DurabilityConversion.preventsUse((ItemStack) (Object) this, user, 1)) ci.cancel();
    }

    @Inject(method = "onUseTick", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$requireContinuedUseEnergy(Level level, LivingEntity user, int remaining, CallbackInfo ci) {
        if (DurabilityConversion.preventsUse((ItemStack) (Object) this, user, 1)) {
            user.stopUsingItem();
            ci.cancel();
        }
    }

    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$showEnergyBar(CallbackInfoReturnable<Boolean> cir) {
        if (DurabilityConversion.isActive((ItemStack) (Object) this)) cir.setReturnValue(true);
    }

    @Inject(method = "getBarWidth", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$showEnergyLevel(CallbackInfoReturnable<Integer> cir) {
        int width = DurabilityConversion.energyBarWidth((ItemStack) (Object) this);
        if (width >= 0) cir.setReturnValue(width);
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$showEnergyColor(CallbackInfoReturnable<Integer> cir) {
        if (DurabilityConversion.isActive((ItemStack) (Object) this)) cir.setReturnValue(Mth.hsvToRgb(1.0F / 3.0F, 1, 1));
    }
}
