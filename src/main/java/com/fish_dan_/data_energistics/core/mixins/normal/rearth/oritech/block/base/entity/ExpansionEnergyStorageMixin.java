package com.fish_dan_.data_energistics.core.mixins.normal.rearth.oritech.block.base.entity;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import rearth.oritech.block.base.entity.ExpandableEnergyStorageBlockEntity;
import rearth.oritech.util.MachineAddonController;

@Restriction(require = @Condition("oritech"))
@Mixin(value = ExpandableEnergyStorageBlockEntity.class, remap = false)
public abstract class ExpansionEnergyStorageMixin implements MachineAddonController, ExpansionCapacity {

    @Shadow
    @Override
    public abstract void updateEnergyContainer();

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        updateEnergyContainer();
    }

    @WrapMethod(method = "updateEnergyContainer")
    private void dataEnergistics$expandNativeCapacity(Operation<Void> original) {
        int level = ((ExpansionLevel) this).dataEnergistics$getExpansionLevel();
        if (level == 0) {
            original.call();
            return;
        }

        var storage = getStorageForAddon();
        // The native update clamps to its own capacity. Reapply the original amount against the expanded capacity.
        long stored = storage.getAmount();
        original.call();
        long capacity = ExpansionEnchantment.feCapacity(storage.getCapacity(), level);
        storage.setMaxInsert(ExpansionEnchantment.feTransferRate(storage.getMaxInsert(), level));
        storage.setMaxExtract(ExpansionEnchantment.feTransferRate(storage.getMaxExtract(), level));
        storage.setCapacity(capacity);
        storage.setAmount(Math.min(stored, capacity));
    }
}
