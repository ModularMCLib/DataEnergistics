package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply.GoetyCandleSouls;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronJob;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyCauldronPattern;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyPackagedJob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.Polarice3.Goety.api.blocks.entities.ISoulCandle;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity.Mode;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Restriction(require = @Condition("goety"))
@Mixin(value = BrewCauldronBlockEntity.class, remap = false)
abstract class BrewCauldronBlockEntityMixin {

    @Shadow
    @Final
    private List<BlockEntity> candlestickBlockEntityList;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$restoreOperation(CallbackInfo callback) {
        var cauldron = (BrewCauldronBlockEntity) (Object) this;
        if (!(cauldron.getLevel() instanceof ServerLevel level)) return;
        if (GoetyPackagedJob.retired(cauldron)) {
            callback.cancel();
            return;
        }
        var id = GoetyPackagedJob.recipe(cauldron);
        if (id == null) return;
        if (cauldron.mode == Mode.CRAFTED || cauldron.mode == Mode.COMPLETED) {
            callback.cancel();
            return;
        }
        if (!GoetyCauldronPattern.ITEM_BREW.equals(id)) {
            var recipe = GoetyCauldronPattern.fixedRecipe(level, id);
            if (recipe == null || !recipe.matches(cauldron.getCraftContainer(), level)) {
                PackagedMachineClaims.get(level).retireOperation(GoetyPackagedJob.claimOwner(cauldron));
                callback.cancel();
                return;
            }
            cauldron.recipeId = null;
            cauldron.recipe = recipe;
        }
        if (!((BrewCauldronBlockEntityAccess) cauldron).dataEnergistics$hasHeatSource()) {
            if (cauldron.heatTime > 0) {
                cauldron.heatTime--;
                cauldron.setChanged();
            }
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void dataEnergistics$recordCompletion(CallbackInfo callback) {
        var cauldron = (BrewCauldronBlockEntity) (Object) this;
        if (!(cauldron.getLevel() instanceof ServerLevel level) ||
                cauldron.mode != Mode.CRAFTED && cauldron.mode != Mode.COMPLETED)
            return;
        var owner = GoetyPackagedJob.claimOwner(cauldron);
        if (owner != null && GoetyPackagedJob.owns(cauldron, owner)) GoetyCauldronJob.recordCompletion(cauldron, level, owner);
    }

    @ModifyVariable(method = "setColor(IZ)V", at = @At("HEAD"), argsOnly = true)
    private boolean dataEnergistics$preserveWaterLevel(boolean update) {
        // The native colour flash temporarily writes level 4 and later resets it to 3.
        return update && GoetyPackagedJob.recipe((BrewCauldronBlockEntity) (Object) this) == null;
    }

    @ModifyExpressionValue(method = { "tick", "brew(Lnet/minecraft/world/entity/player/Player;)V" },
                           at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z"))
    private boolean dataEnergistics$waitForSouls(boolean empty) {
        return empty && !dataEnergistics$canWaitForSupply();
    }

    @Unique
    private boolean dataEnergistics$canWaitForSupply() {
        var cauldron = (BrewCauldronBlockEntity) (Object) this;
        if (GoetyPackagedJob.recipe(cauldron) != null) return true;
        // A brew completes on the tick after its last debit, when its candle may be empty.
        if (cauldron.isBrewing && cauldron.soulTime >= cauldron.getBrewCost()) return true;
        return (cauldron.mode == Mode.CRAFTING || cauldron.mode == Mode.BREWING) &&
                cauldron.getLevel() instanceof ServerLevel level && GoetyCandleSouls.waitingForSupply(level, cauldron.getBlockPos());
    }

    @Inject(method = "drainSouls", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$drainActualSouls(CallbackInfo callback) {
        var cauldron = (BrewCauldronBlockEntity) (Object) this;
        if (candlestickBlockEntityList.isEmpty() && !dataEnergistics$canWaitForSupply()) return;
        var recipe = cauldron.mode == Mode.CRAFTING ? cauldron.getRecipe() : null;
        int cost = recipe == null ? cauldron.getBrewCost() : recipe.getSoulCost();
        for (var entity : candlestickBlockEntityList) {
            if (cauldron.soulTime >= cost) break;
            if (entity instanceof ISoulCandle candle && GoetyCandleSouls.pay(candle, cauldron.getBlockPos())) cauldron.soulTime++;
        }
        callback.cancel();
    }

    @Inject(method = "findCandlesticks", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$findLoadedCandles(CallbackInfo callback) {
        var cauldron = (BrewCauldronBlockEntity) (Object) this;
        if (cauldron.getLevel() instanceof ServerLevel level) {
            GoetyCandleSouls.findPoweredCandles(level, cauldron.getBlockPos(), candlestickBlockEntityList);
            callback.cancel();
        }
    }

    @WrapOperation(method = "findWitchPoles", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState dataEnergistics$loadedWitchPole(Level level, BlockPos pos, Operation<BlockState> original) {
        return level.isLoaded(pos) ? original.call(level, pos) : Blocks.AIR.defaultBlockState();
    }
}
