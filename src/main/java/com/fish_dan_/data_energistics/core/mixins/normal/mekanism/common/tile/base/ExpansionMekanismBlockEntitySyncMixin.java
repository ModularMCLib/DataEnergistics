package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.common.tile.base;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.common.tile.base.TileEntityMekanism;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = TileEntityMekanism.class, remap = false)
public abstract class ExpansionMekanismBlockEntitySyncMixin implements ExpansionCapacity {

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        for (var container : ((TileEntityMekanism) (Object) this).getEnergyContainers(null)) {
            if (container instanceof ExpansionLevel expanded) expanded.dataEnergistics$setExpansionLevel(level);
        }
    }

    @Inject(method = "getReducedUpdateTag", at = @At("RETURN"))
    private void dataEnergistics$syncExpansionLevel(HolderLookup.Provider provider, CallbackInfoReturnable<CompoundTag> cir) {
        int level = ((ExpansionLevel) this).dataEnergistics$getExpansionLevel();
        if (level > 0) cir.getReturnValue().putInt(ExpansionEnchantment.LEVEL_TAG, level);
    }

    @Inject(method = "handleUpdateTag", at = @At("HEAD"))
    private void dataEnergistics$receiveExpansionLevel(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(tag.getInt(ExpansionEnchantment.LEVEL_TAG));
    }
}
