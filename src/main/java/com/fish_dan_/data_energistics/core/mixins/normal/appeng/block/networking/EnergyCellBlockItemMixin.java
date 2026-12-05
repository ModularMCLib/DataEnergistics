package com.fish_dan_.data_energistics.core.mixins.normal.appeng.block.networking;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionItemCapacity;

import appeng.api.ids.AEComponents;
import appeng.block.AEBaseBlockItem;
import appeng.block.networking.EnergyCellBlockItem;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnergyCellBlockItem.class)
public abstract class EnergyCellBlockItemMixin extends AEBaseBlockItem implements ExpansionItemCapacity {

    protected EnergyCellBlockItemMixin(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return super.isBookEnchantable(stack, book) || stack.is(ExpansionEnchantment.SUPPORTED_ITEMS) && ExpansionEnchantment.level(EnchantmentHelper.getEnchantmentsForCrafting(book)) > 0;
    }

    @ModifyReturnValue(method = "getAEMaxPower", at = @At("RETURN"))
    private double dataEnergistics$expandCapacity(double capacity, ItemStack stack) {
        return ExpansionEnchantment.aeCapacity(capacity, ExpansionEnchantment.level(stack));
    }

    @Override
    public void dataEnergistics$clampEnergy(ItemStack stack) {
        var cell = (EnergyCellBlockItem) (Object) this;
        double capacity = cell.getAEMaxPower(stack);
        if (cell.getAECurrentPower(stack) > capacity) stack.set(AEComponents.STORED_ENERGY, capacity);
    }
}
