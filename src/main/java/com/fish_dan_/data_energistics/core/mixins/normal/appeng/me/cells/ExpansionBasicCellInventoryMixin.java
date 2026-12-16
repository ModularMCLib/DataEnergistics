package com.fish_dan_.data_energistics.core.mixins.normal.appeng.me.cells;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.api.stacks.AEKeyType;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.me.cells.BasicCellInventory;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BasicCellInventory.class)
public abstract class ExpansionBasicCellInventoryMixin {

    @Shadow
    @Final
    private ItemStack i;

    @Shadow
    @Final
    private IBasicCellItem cellType;

    @Shadow
    private int maxItemTypes;

    // After the native clamp, before the equal distribution card computes its per-type allowance.
    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lappeng/me/cells/BasicCellInventory;getStoredStacks()Ljava/util/List;"))
    private void dataEnergistics$expandTypeLimit(CallbackInfo ci) {
        if (maxItemTypes == 63 || maxItemTypes == 18 && cellType.getKeyType() == AEKeyType.fluids()) {
            maxItemTypes = ExpansionEnchantment.aeStorageTypes(maxItemTypes, ExpansionEnchantment.level(i));
        }
    }

    @ModifyReturnValue(method = "getTotalBytes", at = @At("RETURN"))
    private long dataEnergistics$expandCellBytes(long bytes) {
        return ExpansionEnchantment.aeStorageBytes(bytes, ExpansionEnchantment.level(i));
    }
}
