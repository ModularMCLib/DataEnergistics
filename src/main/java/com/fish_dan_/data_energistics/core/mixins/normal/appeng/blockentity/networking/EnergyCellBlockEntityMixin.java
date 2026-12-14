package com.fish_dan_.data_energistics.core.mixins.normal.appeng.blockentity.networking;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import appeng.block.networking.EnergyCellBlock;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.me.energy.StoredEnergyAmount;
import appeng.util.SettingsFrom;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnergyCellBlockEntity.class)
public abstract class EnergyCellBlockEntityMixin implements ExpansionCapacity {

    @Shadow
    @Final
    private StoredEnergyAmount stored;

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        var cell = (EnergyCellBlockEntity) (Object) this;
        var block = (EnergyCellBlock) cell.getBlockState().getBlock();
        stored.setMaximum(ExpansionEnchantment.aeCapacity(block.getMaxPower(), level));
    }

    @Inject(method = "importSettings", at = @At("HEAD"))
    private void dataEnergistics$importLevel(SettingsFrom mode, DataComponentMap input, @Nullable Player player, CallbackInfo ci) {
        if (mode == SettingsFrom.DISMANTLE_ITEM) {
            ((ExpansionLevel) this).dataEnergistics$setExpansionLevel(ExpansionEnchantment.level(
                    input.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)));
        }
    }

    @Inject(method = "exportSettings", at = @At("TAIL"))
    private void dataEnergistics$exportLevel(SettingsFrom mode, DataComponentMap.Builder output, @Nullable Player player, CallbackInfo ci) {
        var cell = (EnergyCellBlockEntity) (Object) this;
        int level = ((ExpansionLevel) this).dataEnergistics$getExpansionLevel();
        if (mode == SettingsFrom.DISMANTLE_ITEM && level > 0 && cell.getLevel() != null) {
            output.set(DataComponents.ENCHANTMENTS, ExpansionEnchantment.withLevel(
                    cell.components().getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                    cell.getLevel().registryAccess(), level));
        }
    }
}
