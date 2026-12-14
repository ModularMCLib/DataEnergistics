package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.tile;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.capabilities.energy.EnergyCubeEnergyContainer;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.upgrade.EnergyCubeUpgradeData;
import mekanism.common.upgrade.IUpgradeData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.LongSupplier;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = TileEntityEnergyCube.class, remap = false)
public abstract class ExpansionEnergyCubeMixin implements ExpansionCapacity {

    @Shadow
    public abstract EnergyCubeEnergyContainer getEnergyContainer();

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        ((ExpansionLevel) getEnergyContainer()).dataEnergistics$setExpansionLevel(level);
    }

    @ModifyArg(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/tile/component/TileComponentEjector;<init>(Lmekanism/common/tile/base/TileEntityMekanism;Ljava/util/function/LongSupplier;Z)V"),
            index = 1)
    private LongSupplier dataEnergistics$expandEjectRate(LongSupplier rate) {
        return () -> ExpansionEnchantment.feTransferRate(rate.getAsLong(),
                ((ExpansionLevel) this).dataEnergistics$getExpansionLevel());
    }

    @Inject(method = "parseUpgradeData", at = @At("HEAD"))
    private void dataEnergistics$carryExpansionToNextTier(HolderLookup.Provider provider, IUpgradeData upgrade, CallbackInfo ci) {
        if (upgrade instanceof EnergyCubeUpgradeData cube && cube.energyContainer instanceof ExpansionLevel previous) {
            ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(previous.dataEnergistics$getExpansionLevel());
        }
    }

    @Inject(method = "getReducedUpdateTag", at = @At("RETURN"))
    private void dataEnergistics$syncLevel(HolderLookup.Provider provider, CallbackInfoReturnable<CompoundTag> cir) {
        cir.getReturnValue().putInt(ExpansionEnchantment.LEVEL_TAG, ((ExpansionLevel) this).dataEnergistics$getExpansionLevel());
    }

    @Inject(method = "handleUpdateTag", at = @At("HEAD"))
    private void dataEnergistics$receiveLevel(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(tag.getInt(ExpansionEnchantment.LEVEL_TAG));
    }
}
