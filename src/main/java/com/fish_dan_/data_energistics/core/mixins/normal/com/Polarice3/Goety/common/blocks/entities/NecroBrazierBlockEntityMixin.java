package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.goety.digitalsupply.GoetyCandleSouls;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.GoetyPackagedJob;
import com.fish_dan_.data_energistics.integration.magic.goety.packaged.NecroBrazierAdapter;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import com.Polarice3.Goety.api.blocks.entities.ISoulCandle;
import com.Polarice3.Goety.common.blocks.entities.NecroBrazierBlockEntity;
import com.Polarice3.Goety.common.crafting.BrazierRecipe;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;

@Restriction(require = @Condition("goety"))
@Mixin(value = NecroBrazierBlockEntity.class, remap = false)
abstract class NecroBrazierBlockEntityMixin {

    @Shadow
    @Final
    private List<BlockEntity> candlestickBlockEntityList;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$restoreOperation(CallbackInfo callback) {
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        if (!(brazier.getLevel() instanceof ServerLevel level)) return;
        if (GoetyPackagedJob.retired(brazier)) {
            callback.cancel();
            return;
        }
        var id = GoetyPackagedJob.recipe(brazier);
        if (id == null) return;
        var owner = GoetyPackagedJob.claimOwner(brazier);
        if (!level.getBiome(brazier.getBlockPos()).is(Biomes.DEEP_DARK) ||
                brazier.isEmpty() && GoetyPackagedJob.brazierFinished(level, owner)) {
            callback.cancel();
            return;
        }
        var recipe = NecroBrazierAdapter.recipe(level, id);
        if (recipe == null || !recipe.value().matches(CraftingInput.of(brazier.getContainer().getContainerSize(), 1, brazier.getItems()), level)) {
            PackagedMachineClaims.get(level).retireOperation(owner);
            callback.cancel();
            return;
        }
        brazier.recipeId = null;
        brazier.recipe = recipe.value();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z"))
    private boolean dataEnergistics$waitForSouls(boolean empty) {
        if (!empty) return false;
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        return GoetyPackagedJob.recipe(brazier) == null && (brazier.isEmpty() || !(brazier.getLevel() instanceof ServerLevel level) ||
                !GoetyCandleSouls.waitingForSupply(level, brazier.getBlockPos()));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lcom/Polarice3/Goety/api/blocks/entities/ISoulCandle;getSouls()I"))
    private int dataEnergistics$capProgress(ISoulCandle candle, Operation<Integer> original) {
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        var recipe = brazier.getRecipe();
        return recipe != null && brazier.currentTime >= recipe.getSoulCost() ? 0 : original.call(candle);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lcom/Polarice3/Goety/api/blocks/entities/ISoulCandle;drainSouls(ILnet/minecraft/core/BlockPos;)V"))
    private void dataEnergistics$debitProgress(ISoulCandle candle, int amount, BlockPos pos, Operation<Void> original) {
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        // The native increment immediately following this call must represent an actual debit.
        if (GoetyCandleSouls.pay(candle, pos)) brazier.setChanged();
        else brazier.currentTime--;
    }

    @Inject(method = "findCandlesticks", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$findLoadedCandles(CallbackInfo callback) {
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        if (brazier.getLevel() instanceof ServerLevel level) {
            GoetyCandleSouls.findPoweredCandles(level, brazier.getBlockPos(), candlestickBlockEntityList);
            callback.cancel();
        }
    }

    @WrapOperation(method = "stopBrazier", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private Optional<RecipeHolder<BrazierRecipe>> dataEnergistics$assembleSelectedRecipe(RecipeManager manager,
                                                                                         RecipeType<Recipe<RecipeInput>> type,
                                                                                         RecipeInput input, Level level,
                                                                                         Operation<Optional<RecipeHolder<BrazierRecipe>>> original) {
        var id = GoetyPackagedJob.recipe((NecroBrazierBlockEntity) (Object) this);
        if (id != null && level instanceof ServerLevel server) return Optional.ofNullable(NecroBrazierAdapter.recipe(server, id));
        return original.call(manager, type, input, level);
    }

    @Inject(method = "stopBrazier", at = @At("RETURN"))
    private void dataEnergistics$recordCompletion(boolean finished, CallbackInfo callback) {
        var brazier = (NecroBrazierBlockEntity) (Object) this;
        if (!finished || !(brazier.getLevel() instanceof ServerLevel level)) return;
        var owner = GoetyPackagedJob.claimOwner(brazier);
        if (owner != null && GoetyPackagedJob.owns(brazier, owner)) GoetyPackagedJob.recordBrazierFinished(level, owner);
    }

    @WrapOperation(method = "dropItemStack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean dataEnergistics$protectNativeProduct(Level level, Entity entity, Operation<Boolean> original) {
        if (level instanceof ServerLevel && entity instanceof ItemEntity item) {
            var machine = item.blockPosition().below();
            if (level.getBlockEntity(machine) instanceof NecroBrazierBlockEntity brazier && GoetyPackagedJob.recipe(brazier) != null) {
                item.setDeltaMovement(Vec3.ZERO);
                item.setNoGravity(true);
                item.setNeverPickUp();
            }
        }
        return original.call(level, entity);
    }

    @Inject(method = "canAccept", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$protectInventory(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (GoetyPackagedJob.claimOwner((NecroBrazierBlockEntity) (Object) this) != null) callback.setReturnValue(false);
    }
}
