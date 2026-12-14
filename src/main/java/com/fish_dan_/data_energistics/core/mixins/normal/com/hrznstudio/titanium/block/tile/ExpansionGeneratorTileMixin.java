package com.fish_dan_.data_energistics.core.mixins.normal.com.hrznstudio.titanium.block.tile;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import com.hrznstudio.titanium.block.tile.GeneratorTile;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("industrialforegoing"))
@Mixin(value = GeneratorTile.class, remap = false)
public abstract class ExpansionGeneratorTileMixin {

    @ModifyExpressionValue(method = "serverTick",
                           at = @At(value = "INVOKE", target = "Lcom/hrznstudio/titanium/block/tile/GeneratorTile;getExtractingEnergy()I"))
    private int dataEnergistics$expandActiveOutput(int rate) {
        int level = ((ExpansionLevel) this).dataEnergistics$getExpansionLevel();
        return (int) Math.min(Integer.MAX_VALUE, ExpansionEnchantment.feTransferRate(rate, level));
    }

    @ModifyExpressionValue(method = "lambda$new$0",
                           at = @At(value = "INVOKE", target = "Lcom/hrznstudio/titanium/block/tile/GeneratorTile;getEnergyCapacity()I"))
    private int dataEnergistics$checkAvailableSpace(int capacity) {
        if (((ExpansionLevel) this).dataEnergistics$getExpansionLevel() == 0) return capacity;
        return ((GeneratorTile<?>) (Object) this).getEnergyStorage().getMaxEnergyStored();
    }
}
