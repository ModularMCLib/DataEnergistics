package com.fish_dan_.data_energistics.core.mixins.normal.appeng.client.gui.me.common;

import com.fish_dan_.data_energistics.common.item.order.OrderPackageTarget;

import appeng.api.stacks.AEKey;
import appeng.client.gui.me.common.PendingCraftingJobs;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PendingCraftingJobs.class)
@NullMarked
abstract class PendingCraftingJobsMixin {

    // AE2 still needs the finished status to remove the job and release its terminal pin.
    @ModifyExpressionValue(method = "jobStatus",
                           at = @At(value = "INVOKE", target = "Lappeng/core/AEConfig;isNotifyForFinishedCraftingJobs()Z"))
    private static boolean dataEnergistics$shouldNotifyCompletion(boolean enabled, @Local(argsOnly = true) AEKey what) {
        return enabled && OrderPackageTarget.get().resolveMarkedTarget(what).isEmpty();
    }
}
