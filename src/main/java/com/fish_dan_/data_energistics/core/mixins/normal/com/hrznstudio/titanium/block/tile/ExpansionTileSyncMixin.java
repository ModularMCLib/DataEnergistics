package com.fish_dan_.data_energistics.core.mixins.normal.com.hrznstudio.titanium.block.tile;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import com.hrznstudio.titanium.block.tile.BasicTile;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Titanium's update packets call saveAdditional and loadAdditional directly. */
@Restriction(require = @Condition("industrialforegoing"))
@Mixin(value = BasicTile.class, remap = false)
public abstract class ExpansionTileSyncMixin {

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void dataEnergistics$writeLevel(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this instanceof ExpansionCapacity) {
            tag.putInt(ExpansionEnchantment.LEVEL_TAG, ((ExpansionLevel) this).dataEnergistics$getExpansionLevel());
        }
    }

    @Inject(method = "loadAdditional", at = @At("HEAD"))
    private void dataEnergistics$readLevel(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this instanceof ExpansionCapacity && tag.contains(ExpansionEnchantment.LEVEL_TAG)) {
            ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(tag.getInt(ExpansionEnchantment.LEVEL_TAG));
        }
    }
}
