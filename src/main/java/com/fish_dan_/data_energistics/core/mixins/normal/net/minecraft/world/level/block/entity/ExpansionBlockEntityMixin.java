package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.world.level.block.entity;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionCapacity;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.entity.BlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntity.class)
public abstract class ExpansionBlockEntityMixin implements ExpansionLevel {

    @Unique
    private int dataEnergistics$expansionLevel;

    @Override
    public int dataEnergistics$getExpansionLevel() {
        return dataEnergistics$expansionLevel;
    }

    @Override
    public void dataEnergistics$setExpansionLevel(int level) {
        if (!(this instanceof ExpansionCapacity capacity)) return;

        var blockEntity = (BlockEntity) (Object) this;
        int normalized = level > 0 && new ItemStack(blockEntity.getBlockState().getBlock()).is(ExpansionEnchantment.SUPPORTED_ITEMS) ? ExpansionEnchantment.normalizeLevel(level) : 0;
        if (normalized == dataEnergistics$expansionLevel) return;

        dataEnergistics$expansionLevel = normalized;
        capacity.dataEnergistics$updateExpansionCapacity(normalized);
    }

    @Inject(method = { "loadWithComponents", "loadCustomOnly" }, at = @At("HEAD"))
    private void dataEnergistics$restoreCapacity(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this instanceof ExpansionCapacity) {
            dataEnergistics$setExpansionLevel(tag.getInt(ExpansionEnchantment.LEVEL_TAG));
        }
    }

    @Inject(method = "loadWithComponents", at = @At("RETURN"))
    private void dataEnergistics$recoverLegacyExpansionLevel(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        // Older saves clipped the placed level to V but could retain the full enchantment in the item components.
        if (dataEnergistics$expansionLevel != 5 || !tag.contains("components")) return;

        var components = ((BlockEntity) (Object) this).components();
        int originalLevel = ExpansionEnchantment.level(components.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        if (originalLevel > dataEnergistics$expansionLevel) dataEnergistics$setExpansionLevel(originalLevel);
    }

    @Inject(method = "saveWithoutMetadata", at = @At("RETURN"))
    private void dataEnergistics$saveLevel(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (dataEnergistics$expansionLevel > 0) {
            cir.getReturnValue().putInt(ExpansionEnchantment.LEVEL_TAG, dataEnergistics$expansionLevel);
        }
    }

    @Inject(method = "applyComponents", at = @At("HEAD"))
    private void dataEnergistics$applyItemLevel(DataComponentMap components, DataComponentPatch patch, CallbackInfo ci) {
        if (!(this instanceof ExpansionCapacity)) return;

        var input = PatchedDataComponentMap.fromPatch(components, patch);
        dataEnergistics$setExpansionLevel(ExpansionEnchantment.level(input.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)));
    }

    @Inject(method = "collectComponents", at = @At("RETURN"), cancellable = true)
    private void dataEnergistics$exportItemLevel(CallbackInfoReturnable<DataComponentMap> cir) {
        var blockEntity = (BlockEntity) (Object) this;
        if (dataEnergistics$expansionLevel == 0 || blockEntity.getLevel() == null) return;
        var existing = cir.getReturnValue();
        cir.setReturnValue(DataComponentMap.builder().addAll(existing).set(DataComponents.ENCHANTMENTS,
                ExpansionEnchantment.withLevel(existing.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                        blockEntity.getLevel().registryAccess(), dataEnergistics$expansionLevel))
                .build());
    }
}
