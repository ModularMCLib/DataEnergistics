package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.level.storage.loot;

import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapFishingLoot;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(LootPool.class)
public abstract class PhaseSwapLootPoolMixin implements PhaseSwapFishingLoot.TreasurePool {

    @Unique
    private boolean dataEnergistics$hasPhaseSwapBook;

    @Override
    public void dataEnergistics$enablePhaseSwapBook() {
        dataEnergistics$hasPhaseSwapBook = true;
    }

    @WrapOperation(method = "addRandomItem", at = @At(value = "INVOKE", target = "Lorg/apache/commons/lang3/mutable/MutableInt;intValue()I", ordinal = 0))
    private int dataEnergistics$rollPhaseSwapBook(MutableInt total, Operation<Integer> original, Consumer<ItemStack> output, LootContext context) {
        int weight = original.call(total);
        return dataEnergistics$hasPhaseSwapBook && PhaseSwapFishingLoot.trySelectBook(context, weight, output) ? 0 : weight;
    }
}
