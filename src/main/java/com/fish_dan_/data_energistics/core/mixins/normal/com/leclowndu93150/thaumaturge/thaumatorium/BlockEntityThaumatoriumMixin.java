package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.thaumatorium;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativePackagedJob;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativeRecipeSelection;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.ThaumatoriumAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatorium;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.work.RecipeQueue;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.work.RequirementTracker;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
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

import java.util.Map;
import java.util.UUID;

@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = BlockEntityThaumatorium.class, remap = false)
abstract class BlockEntityThaumatoriumMixin implements ThaumatoriumAccess {

    @Shadow
    @Final
    private RecipeQueue queue;

    @Shadow
    @Final
    private RequirementTracker requirements;

    @Shadow
    @Final
    private Map<ResourceLocation, UUID> crafters;

    @Shadow
    protected abstract void resetSelection();

    @WrapOperation(method = "toggleRecipe",
                   at = @At(value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/content/recipe/crucible/CrucibleRecipe;doesPassGate(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean dataEnergistics$authorized(CrucibleRecipe recipe, Player player, Operation<Boolean> original) {
        return NativeRecipeSelection.grants(player, recipe) || original.call(recipe, player);
    }

    @Inject(method = "work", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$pauseRetiredJob(ServerLevel level, BlockPos pos, CallbackInfo callback) {
        var owner = NativePackagedJob.owner(level, (BlockEntityThaumatorium) (Object) this);
        if (owner != null && PackagedMachineClaims.get(level).structureRemoved(owner)) callback.cancel();
    }

    @WrapOperation(method = "complete",
                   at = @At(value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/api/items/InvHelper;eject(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/item/ItemStack;)V"))
    private void dataEnergistics$routeProduct(Level level, BlockPos pos, Direction side, ItemStack product, Operation<Void> original) {
        var server = (ServerLevel) level;
        var owner = NativePackagedJob.owner(server, (BlockEntityThaumatorium) (Object) this);
        if (owner == null) original.call(level, pos, side, product);
        else NativePackagedJob.recordProduct(server, owner, product);
    }

    @Override
    public void dataEnergistics$removeRecipe(ResourceLocation recipeId) {
        if (this.queue.remove(recipeId)) {
            this.crafters.remove(recipeId);
            this.resetSelection();
            ((BlockEntityThaumatorium) (Object) this).setChangedAndSync();
        }
    }

    @Override
    public void dataEnergistics$recoverDeposits(CompoundTag deposits) {
        var received = this.requirements.received();
        var recovered = new CompoundTag();
        for (var entry : received.entries()) {
            var id = entry.aspect().unwrapKey().orElseThrow().location().toString();
            int amount = Math.min(entry.amount(), deposits.getInt(id));
            if (amount > 0) {
                received = received.remove(entry.aspect(), amount);
                recovered.putInt(id, amount);
            }
        }
        for (var key : deposits.getAllKeys()) deposits.putInt(key, recovered.getInt(key));
        this.requirements.restoreReceived(received);
        ((BlockEntityThaumatorium) (Object) this).setChangedAndSync();
    }
}
