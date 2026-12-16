package com.fish_dan_.data_energistics.core.mixins.normal.appeng.items.tools.powered.powersink;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.items.tools.powered.powersink.AEBasePoweredItem;

import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(AEBasePoweredItem.class)
public abstract class ExpansionPoweredItemMixin {

    @ModifyReturnValue(method = "getAEMaxPower", at = @At("RETURN"))
    private double dataEnergistics$expandCapacity(double capacity, ItemStack stack) {
        return ExpansionEnchantment.aeCapacity(capacity, ExpansionEnchantment.level(stack));
    }

    // AE2 stores the card-adjusted base and then clamps the charge against that same raw value.
    @ModifyArg(method = "setAEMaxPower",
               at = @At(value = "INVOKE",
                        target = "Lappeng/items/tools/powered/powersink/AEBasePoweredItem;setAECurrentPower(Lnet/minecraft/world/item/ItemStack;D)V"),
               index = 1)
    private double dataEnergistics$keepExpandedCharge(ItemStack stack, double base) {
        var item = (AEBasePoweredItem) (Object) this;
        return Math.min(item.getAECurrentPower(stack), ExpansionEnchantment.aeCapacity(base, ExpansionEnchantment.level(stack)));
    }
}
