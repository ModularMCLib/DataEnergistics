package com.fish_dan_.data_energistics.core.mixins.normal.com.rekindled.embers.blockentity;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.rekindled.embers.blockentity.CrystalCellBlockEntity;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Restriction(require = @Condition("embers"))
@Mixin(value = CrystalCellBlockEntity.class, remap = false)
public abstract class ExpansionCrystalCellMixin {

    // Growth and its client packet write back the native capacity. Rendering reads the expanded value.
    @ModifyExpressionValue(method = "commonTick",
                           slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/rekindled/embers/api/power/IEmberCapability;getEmberCapacity()D", ordinal = 3),
                                          to = @At(value = "INVOKE", target = "Lcom/rekindled/embers/network/message/MessageCrystalCellGrowFX;<init>(Lnet/minecraft/core/BlockPos;D)V")),
                           at = @At(value = "INVOKE", target = "Lcom/rekindled/embers/api/power/IEmberCapability;getEmberCapacity()D"),
                           require = 3)
    private static double dataEnergistics$nativeGrowth(double capacity, Level level, BlockPos pos, BlockState state, CrystalCellBlockEntity cell) {
        return capacity / (1 + 2 * ((ExpansionLevel) cell).dataEnergistics$getExpansionLevel());
    }
}
