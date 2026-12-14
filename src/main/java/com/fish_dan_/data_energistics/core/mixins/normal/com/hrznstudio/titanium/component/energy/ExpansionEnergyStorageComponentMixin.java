package com.fish_dan_.data_energistics.core.mixins.normal.com.hrznstudio.titanium.component.energy;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.neoforged.neoforge.energy.EnergyStorage;

import com.hrznstudio.titanium.component.energy.EnergyStorageComponent;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Restriction(require = @Condition("industrialforegoing"))
@Mixin(value = EnergyStorageComponent.class, remap = false)
public abstract class ExpansionEnergyStorageComponentMixin extends EnergyStorage implements ExpansionCapacity {

    @Unique
    private int dataEnergistics$baseCapacity;
    @Unique
    private int dataEnergistics$baseMaxReceive;
    @Unique
    private int dataEnergistics$baseMaxExtract;

    protected ExpansionEnergyStorageComponentMixin(int capacity, int maxReceive, int maxExtract) {
        super(capacity, maxReceive, maxExtract);
    }

    @Inject(method = "<init>(IIIII)V", at = @At("RETURN"))
    private void dataEnergistics$captureNativeLimits(CallbackInfo ci) {
        this.dataEnergistics$baseCapacity = this.capacity;
        this.dataEnergistics$baseMaxReceive = this.maxReceive;
        this.dataEnergistics$baseMaxExtract = this.maxExtract;
    }

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        capacity = (int) Math.min(Integer.MAX_VALUE, ExpansionEnchantment.feCapacity(dataEnergistics$baseCapacity, level));
        maxReceive = (int) Math.min(Integer.MAX_VALUE, ExpansionEnchantment.feTransferRate(dataEnergistics$baseMaxReceive, level));
        maxExtract = (int) Math.min(Integer.MAX_VALUE, ExpansionEnchantment.feTransferRate(dataEnergistics$baseMaxExtract, level));
        energy = Math.min(energy, capacity);
    }
}
