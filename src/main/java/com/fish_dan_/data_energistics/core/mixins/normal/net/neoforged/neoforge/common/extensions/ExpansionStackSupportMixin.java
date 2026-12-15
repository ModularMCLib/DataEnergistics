package com.fish_dan_.data_energistics.core.mixins.normal.net.neoforged.neoforge.common.extensions;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Some powered items reject all books. Only override that decision for Expansion on supported stacks. */
@Mixin(IItemStackExtension.class)
public interface ExpansionStackSupportMixin {

    @ModifyReturnValue(method = { "supportsEnchantment", "isPrimaryItemFor" }, at = @At("RETURN"))
    private boolean dataEnergistics$allowExpansion(boolean supported, Holder<Enchantment> enchantment) {
        return supported || enchantment.is(ExpansionEnchantment.KEY) && ExpansionEnchantment.supports((ItemStack) (Object) this);
    }

    @ModifyReturnValue(method = "isBookEnchantable", at = @At("RETURN"))
    private boolean dataEnergistics$allowExpansionBook(boolean supported, ItemStack book) {
        if (supported) return true;
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(book);
        return enchantments.size() == 1 && ExpansionEnchantment.level(enchantments) > 0 && ExpansionEnchantment.supports((ItemStack) (Object) this);
    }
}
