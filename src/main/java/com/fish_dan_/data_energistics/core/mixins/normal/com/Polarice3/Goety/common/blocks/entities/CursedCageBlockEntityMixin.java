package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities;

import com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply.GoetyMachineRange;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.Polarice3.Goety.common.blocks.entities.ArcaBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("goety"))
@Mixin(value = CursedCageBlockEntity.class, remap = false)
abstract class CursedCageBlockEntityMixin {

    @WrapOperation(method = "decreaseSouls", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private @Nullable BlockEntity dataEnergistics$loadedArca(Level level, @Nullable BlockPos pos, Operation<BlockEntity> original) {
        return pos != null && GoetyMachineRange.loadedEntity(level, pos) instanceof ArcaBlockEntity arca ? arca : null;
    }
}
