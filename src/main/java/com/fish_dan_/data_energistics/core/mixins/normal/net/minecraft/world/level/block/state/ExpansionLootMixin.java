package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.level.block.state;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(BlockStateBase.class)
public abstract class ExpansionLootMixin {

    @Inject(method = "getDrops", at = @At("RETURN"))
    private void dataEnergistics$keepExpansion(LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> cir) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ExpansionLevel expanded)) return;
        int level = expanded.dataEnergistics$getExpansionLevel();
        if (level == 0) return;

        var block = ((BlockStateBase) (Object) this).getBlock();
        for (var stack : cir.getReturnValue()) {
            if (stack.getItem() instanceof BlockItem item && item.getBlock() == block) {
                var existing = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
                if (ExpansionEnchantment.level(existing) != level) {
                    stack.set(DataComponents.ENCHANTMENTS, ExpansionEnchantment.withLevel(existing, params.getLevel().registryAccess(), level));
                }
                return;
            }
        }
    }
}
