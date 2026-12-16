package com.fish_dan_.data_energistics.core.mixins.normal.com.buuz135.industrial.block.tile;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;

import com.buuz135.industrial.block.tile.IndustrialGeneratorTile;
import com.buuz135.industrial.block.tile.IndustrialMachineTile;
import com.hrznstudio.titanium.block.tile.PoweredTile;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;

@Restriction(require = @Condition("industrialforegoing"))
@Mixin(value = { IndustrialMachineTile.class, IndustrialGeneratorTile.class }, remap = false)
public abstract class ExpansionIndustrialTileMixin implements ExpansionCapacity {

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        var machine = (PoweredTile<?>) (Object) this;
        if (machine.getEnergyStorage() instanceof ExpansionCapacity energy) energy.dataEnergistics$updateExpansionCapacity(level);

        var tanks = machine.getMultiTankComponent();
        if (tanks == null) return;
        for (var tank : tanks.getTanks()) {
            ((ExpansionCapacity) tank).dataEnergistics$updateExpansionCapacity(level);
        }
    }
}
