package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.inventory;

import com.fish_dan_.data_energistics.common.enchantment.stance.StandardStanceEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.trident.SkewerEnchantment;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.stream.Stream;

@Mixin(EnchantmentMenu.class)
public abstract class DisplayedEnchantmentCostMixin {

    @WrapOperation(method = "getEnchantmentList", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;selectEnchantment(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;ILjava/util/stream/Stream;)Ljava/util/List;"))
    private List<EnchantmentInstance> dataEnergistics$filterByDisplayedCost(RandomSource random, ItemStack stack, int cost,
                                                                            Stream<Holder<Enchantment>> candidates,
                                                                            Operation<List<EnchantmentInstance>> original) {
        // Vanilla randomizes the enchanting power after checking the displayed offer.
        if (cost < SkewerEnchantment.MINIMUM_TABLE_COST) {
            candidates = candidates.filter(enchantment -> !enchantment.is(SkewerEnchantment.KEY));
        }
        if (cost < StandardStanceEnchantment.MINIMUM_TABLE_COST) {
            candidates = candidates.filter(enchantment -> !enchantment.is(StandardStanceEnchantment.KEY));
        }
        return original.call(random, stack, cost, candidates);
    }
}
