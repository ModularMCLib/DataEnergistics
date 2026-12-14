package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.entity;

import com.fish_dan_.data_energistics.common.enchantment.stance.StandardStanceEnchantment;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class StandardStanceBowDrawMixin {

    @WrapOperation(method = "updateUsingItem", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/event/EventHooks;onItemUseTick(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;I)I"))
    private int dataEnergistics$advanceBowDraw(LivingEntity user, ItemStack stack, int remaining, Operation<Integer> original) {
        int duration = original.call(user, stack, remaining);
        if (!(stack.getItem() instanceof BowItem)) return duration;
        return StandardStanceEnchantment.advanceBowDraw(stack, user.registryAccess(), stack.getUseDuration(user), duration);
    }
}
