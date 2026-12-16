package com.fish_dan_.data_energistics.core.mixins.normal.com.hrznstudio.titanium.component.fluid;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import com.hrznstudio.titanium.component.fluid.FluidTankComponent;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("industrialforegoing"))
@Mixin(value = FluidTankComponent.class, remap = false)
public abstract class ExpansionFluidTankComponentMixin extends FluidTank implements ExpansionCapacity {

    @Unique
    private int dataEnergistics$baseCapacity;

    protected ExpansionFluidTankComponentMixin(int capacity) {
        super(capacity);
    }

    @Inject(method = "<init>(Ljava/lang/String;III)V", at = @At("RETURN"))
    private void dataEnergistics$captureNativeCapacity(CallbackInfo ci) {
        dataEnergistics$baseCapacity = capacity;
    }

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        setCapacity(ExpansionEnchantment.fluidCapacity(dataEnergistics$baseCapacity, level));
    }

    // NeoForge's fill computes capacity - amount, which would accept a negative amount after a downgrade.
    @Inject(method = { "fill", "fillForced" }, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$protectExcessFluid(CallbackInfoReturnable<Integer> cir) {
        if (getFluidAmount() > capacity) cir.setReturnValue(0);
    }
}
