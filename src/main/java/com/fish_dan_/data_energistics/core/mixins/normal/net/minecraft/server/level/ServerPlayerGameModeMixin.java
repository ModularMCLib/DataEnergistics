package com.fish_dan_.data_energistics.core.mixins.normal.net.minecraft.server.level;

import com.fish_dan_.data_energistics.common.enchantment.swordqi.SwordQiEnchantment;
import com.fish_dan_.data_energistics.common.terminal.player.session.TerminalSessions;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalMachineMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes actual use deltas without changing the stack supplied to vanilla or third-party item logic. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    @Final
    protected ServerPlayer player;

    // Reached only on START, after the interaction event and vanilla reach checks.
    @Inject(method = "handleBlockBreakAction", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z"))
    private void dataEnergistics$launchSwordQi(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face,
                                               int maxBuildHeight, int sequence, CallbackInfo ci,
                                               @Share("swordQiWeapon") LocalRef<@Nullable ItemStack> chargedWeapon) {
        ItemStack weapon = player.getMainHandItem();
        if (SwordQiEnchantment.tryLaunch(player, weapon, 1)) chargedWeapon.set(weapon);
    }

    @Inject(method = "handleBlockBreakAction", at = @At("RETURN"))
    private void dataEnergistics$paySwordQiAfterBlockAttack(BlockPos pos, ServerboundPlayerActionPacket.Action action, Direction face,
                                                            int maxBuildHeight, int sequence, CallbackInfo ci,
                                                            @Share("swordQiWeapon") LocalRef<@Nullable ItemStack> chargedWeapon) {
        ItemStack weapon = chargedWeapon.get();
        if (weapon != null) {
            player.resetAttackStrengthTicker();
            weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        }
    }

    @WrapMethod(method = "useItemOn")
    private InteractionResult dataEnergistics$payBlockUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                                          BlockHitResult hit, Operation<InteractionResult> original) {
        var use = TerminalSessions.beginItemUse(player);
        InteractionResult result = original.call(player, level, stack, hand, hit);
        TerminalSessions.finishItemUse(player, use);
        return result;
    }

    @WrapMethod(method = "useItem")
    private InteractionResult dataEnergistics$payItemUse(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
                                                         Operation<InteractionResult> original) {
        var use = TerminalSessions.beginItemUse(player);
        InteractionResult result = original.call(player, level, stack, hand);
        TerminalSessions.finishItemUse(player, use);
        return result;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;"))
    private ItemInteractionResult dataEnergistics$bindItemInteraction(BlockState state, ItemStack stack, Level level, Player player, InteractionHand hand,
                                                                      BlockHitResult hit, Operation<ItemInteractionResult> original) {
        var previous = player.containerMenu;
        var machine = state.hasBlockEntity() ? level.getBlockEntity(hit.getBlockPos()) : null;
        var result = original.call(state, stack, level, player, hand, hit);
        if (result.consumesAction()) dataEnergistics$bindMachine(player, previous, machine);
        return result;
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;useWithoutItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult dataEnergistics$bindBlockInteraction(BlockState state, Level level, Player player,
                                                                   BlockHitResult hit, Operation<InteractionResult> original) {
        var previous = player.containerMenu;
        var machine = state.hasBlockEntity() ? level.getBlockEntity(hit.getBlockPos()) : null;
        var result = original.call(state, level, player, hit);
        if (result.consumesAction()) dataEnergistics$bindMachine(player, previous, machine);
        return result;
    }

    @Unique
    private static void dataEnergistics$bindMachine(Player player, AbstractContainerMenu previous, @Nullable BlockEntity machine) {
        if (machine != null && player.containerMenu != previous && player.containerMenu != player.inventoryMenu)
            ((TerminalMachineMenu) player.containerMenu).dataEnergistics$bindMachine(machine);
    }
}
