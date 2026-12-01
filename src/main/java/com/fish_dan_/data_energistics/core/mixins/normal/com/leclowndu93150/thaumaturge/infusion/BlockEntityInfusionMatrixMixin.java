package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.infusion;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.InfusionMatrixAdapter;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged.NativePackagedJob;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.EssentiaSources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
abstract class BlockEntityInfusionMatrixMixin {

    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$pauseUnavailableJob(ServerLevel level, CallbackInfo callback) {
        var matrix = (BlockEntityInfusionMatrix) (Object) this;
        var owner = NativePackagedJob.owner(level, matrix);
        if (owner != null && (PackagedMachineClaims.get(level).structureRemoved(owner) || !InfusionMatrixAdapter.areaLoaded(level, matrix.getBlockPos()))) callback.cancel();
    }

    @WrapOperation(method = "drainEssentiaCycle",
                   at = @At(value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/content/infusion/EssentiaSources;drain(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/Holder;I)Z"))
    private boolean dataEnergistics$takePackagedEssentia(EssentiaSources source, ServerLevel level, Holder<IAspect> aspect, int delay,
                                                         Operation<Boolean> original) {
        var owner = NativePackagedJob.owner(level, (BlockEntityInfusionMatrix) (Object) this);
        return owner != null && InfusionMatrixAdapter.drainPackagedEssentia(level, owner, aspect) || original.call(source, level, aspect, delay);
    }

    @WrapOperation(method = "finishCraft",
                   at = @At(value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/content/infusion/BlockEntityPedestal;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void dataEnergistics$recordProduct(BlockEntityPedestal pedestal, ItemStack product, Operation<Void> original, ServerLevel level) {
        original.call(pedestal, product);
        var owner = NativePackagedJob.owner(level, (BlockEntityInfusionMatrix) (Object) this);
        if (owner != null) NativePackagedJob.recordProduct(level, owner, product);
    }
}
