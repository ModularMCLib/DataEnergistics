package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities;

import com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply.GoetyMachineRange;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.Polarice3.Goety.common.blocks.entities.SoulCandlestickBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("goety"))
@Mixin(value = SoulCandlestickBlockEntity.class, remap = false)
abstract class SoulCandlestickBlockEntityMixin {

    @ModifyExpressionValue(method = "drainSouls(ILnet/minecraft/core/BlockPos;)V",
                           at = @At(value = "INVOKE", target = "Lcom/Polarice3/Goety/common/blocks/entities/CursedCageBlockEntity;getSouls()I"))
    private int dataEnergistics$allowExactDebit(int balance, @Local(argsOnly = true) int requested) {
        // Goety uses a strict comparison here, although its machines accept a candle with one soul.
        return balance == requested && balance > 0 && balance < Integer.MAX_VALUE ? balance + 1 : balance;
    }

    @WrapOperation(method = "checkCage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private @Nullable BlockEntity dataEnergistics$loadedCage(Level level, BlockPos pos, Operation<BlockEntity> original) {
        return GoetyMachineRange.loadedEntity(level, pos);
    }
}
