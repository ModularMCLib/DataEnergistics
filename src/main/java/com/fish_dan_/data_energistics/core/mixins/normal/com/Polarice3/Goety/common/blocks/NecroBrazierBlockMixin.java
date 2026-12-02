package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyPackagedJob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.Polarice3.Goety.common.blocks.NecroBrazierBlock;
import com.Polarice3.Goety.common.blocks.entities.NecroBrazierBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("goety"))
@Mixin(value = NecroBrazierBlock.class, remap = false)
abstract class NecroBrazierBlockMixin {

    @Inject(method = "useItemOn", remap = true, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$protectItems(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> callback) {
        if (level instanceof ServerLevel server && PackagedMachineClaims.get(server).owner(pos) != null) {
            callback.setReturnValue(ItemInteractionResult.CONSUME);
        }
    }

    @Inject(method = "entityInside", remap = true, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$protectEntityInput(BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo callback) {
        if (entity instanceof ItemEntity &&
                level instanceof ServerLevel server && PackagedMachineClaims.get(server).owner(pos) != null)
            callback.cancel();
    }

    @WrapOperation(method = "onRemove",
                   remap = true,
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/Containers;dropContents(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/NonNullList;)V"))
    private void dataEnergistics$retainPackagedInputs(Level level, BlockPos pos, NonNullList<ItemStack> inventory, Operation<Void> original) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof NecroBrazierBlockEntity brazier) {
            var owner = GoetyPackagedJob.claimOwner(brazier);
            if (owner != null && GoetyPackagedJob.owns(brazier, owner)) {
                GoetyPackagedJob.recordBrazierRemoval(server, owner, inventory);
                return;
            }
        }
        original.call(level, pos, inventory);
    }
}
