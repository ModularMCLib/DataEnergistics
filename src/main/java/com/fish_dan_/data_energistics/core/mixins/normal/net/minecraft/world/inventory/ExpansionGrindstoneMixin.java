package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.inventory;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionItemCapacity;

import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(GrindstoneMenu.class)
public abstract class ExpansionGrindstoneMixin {

    @WrapOperation(method = "removeNonCursesFrom",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;updateEnchantments(Lnet/minecraft/world/item/ItemStack;Ljava/util/function/Consumer;)Lnet/minecraft/world/item/enchantment/ItemEnchantments;"))
    private ItemEnchantments dataEnergistics$clampAfterDisenchanting(ItemStack stack, Consumer<ItemEnchantments.Mutable> update,
                                                                     Operation<ItemEnchantments> original) {
        int previousLevel = ExpansionEnchantment.level(stack);
        var enchantments = original.call(stack, update);
        if (previousLevel > ExpansionEnchantment.level(enchantments) && stack.getItem() instanceof ExpansionItemCapacity capacity) {
            capacity.dataEnergistics$clampEnergy(stack);
        }
        return enchantments;
    }
}
