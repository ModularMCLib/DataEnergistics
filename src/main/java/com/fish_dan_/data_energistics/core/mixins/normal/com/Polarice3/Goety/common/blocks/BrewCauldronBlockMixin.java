package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronJob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.Polarice3.Goety.common.blocks.BrewCauldronBlock;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("goety"))
@Mixin(value = BrewCauldronBlock.class, remap = false)
abstract class BrewCauldronBlockMixin {

    @Inject(method = "useItemOn", remap = true, at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$protectContents(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                 InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> callback) {
        if (!(level instanceof ServerLevel server) || PackagedMachineClaims.get(server).owner(pos) == null) return;
        if (stack.is(Items.WATER_BUCKET) &&
                level.getBlockEntity(pos) instanceof BrewCauldronBlockEntity cauldron &&
                GoetyCauldronJob.waitingForWater(cauldron))
            return;
        callback.setReturnValue(ItemInteractionResult.CONSUME);
    }

    @WrapOperation(method = "entityInside",
                   remap = true,
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private @Nullable BlockEntity dataEnergistics$protectEntityInput(Level level, BlockPos pos, Operation<BlockEntity> original) {
        return level instanceof ServerLevel server && PackagedMachineClaims.get(server).owner(pos) != null ? null : original.call(level, pos);
    }
}
