package com.fish_dan_.data_energistics.core.mixins.normal.appeng.me.cells;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.me.cells.BasicCellInventory;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(BasicCellInventory.class)
public abstract class ExpansionBasicCellInventoryMixin {

    @Shadow
    @Final
    private ItemStack i;

    // AE2 clamps the item limit before computing the equal distribution card's per-type allowance.
    @ModifyExpressionValue(method = "<init>",
                           at = @At(value = "INVOKE",
                                    target = "Lappeng/api/storage/cells/IBasicCellItem;getTotalTypes(Lnet/minecraft/world/item/ItemStack;)I"))
    private int dataEnergistics$expandGenericTypeLimit(int types) {
        return ExpansionEnchantment.aeStorageTypes(types, ExpansionEnchantment.level(i));
    }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 63))
    private int dataEnergistics$expandTypeCeiling(int ceiling) {
        return ExpansionEnchantment.aeStorageTypes(ceiling, ExpansionEnchantment.level(i));
    }

    @ModifyReturnValue(method = "getTotalBytes", at = @At("RETURN"))
    private long dataEnergistics$expandCellBytes(long bytes) {
        return ExpansionEnchantment.aeStorageBytes(bytes, ExpansionEnchantment.level(i));
    }
}
