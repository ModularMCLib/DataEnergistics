package com.fish_dan_.data_energistics.core.mixins.normal.com.rekindled.embers.power;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.nbt.CompoundTag;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.rekindled.embers.power.DefaultEmberCapability;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Restriction(require = @Condition("embers"))
@Mixin(value = DefaultEmberCapability.class, remap = false)
public abstract class ExpansionEmberStorageMixin implements ExpansionCapacity {

    @Unique
    private int dataEnergistics$level;

    @Override
    public void dataEnergistics$updateExpansionCapacity(int level) {
        dataEnergistics$level = level;
        var storage = (DefaultEmberCapability) (Object) this;
        if (storage.getEmber() > storage.getEmberCapacity()) storage.setEmber(storage.getEmberCapacity());
    }

    // Only the first read in writeToNBT clamps the charge. The second must save the native capacity.
    @ModifyExpressionValue(method = { "getEmberCapacity", "setEmber", "setEmberCapacity", "addAmount", "removeAmount", "writeToNBT" },
                           at = @At(value = "FIELD", target = "Lcom/rekindled/embers/power/DefaultEmberCapability;capacity:D", opcode = Opcodes.GETFIELD, ordinal = 0))
    private double dataEnergistics$expandLimit(double capacity) {
        return capacity * (1 + 2 * dataEnergistics$level);
    }

    @ModifyExpressionValue(method = "addAmount",
                           at = @At(value = "FIELD", target = "Lcom/rekindled/embers/power/DefaultEmberCapability;capacity:D", ordinal = 1))
    private double dataEnergistics$clampInsertion(double capacity) {
        return dataEnergistics$expandLimit(capacity);
    }

    // Ember machines also build client update tags directly from this capability.
    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void dataEnergistics$syncLevel(CompoundTag tag, CallbackInfo ci) {
        if (dataEnergistics$level > 0) tag.putInt(ExpansionEnchantment.LEVEL_TAG, dataEnergistics$level);
    }
}
