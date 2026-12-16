package com.fish_dan_.data_energistics.core.mixins.normal.cn.dancingsnow.neoecoae.storage;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.world.item.ItemStack;

import cn.dancingsnow.neoecoae.storage.ECOStorageCell;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("neoecoae"))
@Pseudo
@Mixin(value = ECOStorageCell.class, remap = false)
public abstract class ExpansionECOStorageCellMixin {

    @Shadow
    @Final
    protected ItemStack cellStack;

    @Shadow
    public abstract long getTotalBytes();

    @Shadow
    public abstract long getUsedBytes();

    @ModifyReturnValue(method = "getTotalBytes", at = @At("RETURN"))
    private long dataEnergistics$expandMatrixBytes(long bytes) {
        return ExpansionEnchantment.aeStorageBytes(bytes, ExpansionEnchantment.level(cellStack));
    }

    // ECO adds unused slots in the last byte even after free bytes have been clamped to zero.
    @ModifyReturnValue(method = "getRemainingItemCount", at = @At("RETURN"))
    private long dataEnergistics$blockOverfilledInserts(long remaining) {
        return remaining > 0 && getUsedBytes() > getTotalBytes() ? 0 : remaining;
    }
}
