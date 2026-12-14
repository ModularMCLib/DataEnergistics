package com.fish_dan_.data_energistics.core.mixins.normal.appeng.client.gui.me.common;

import com.fish_dan_.data_energistics.common.item.order.OrderPackageTarget;

import appeng.api.stacks.AEKey;
import appeng.client.gui.me.common.FinishedJobToast;
import appeng.client.gui.me.common.PendingCraftingJobs;
import appeng.core.AEConfig;
import appeng.core.network.clientbound.CraftingJobStatusPacket;

import net.minecraft.client.Minecraft;

import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(PendingCraftingJobs.class)
@NullMarked
abstract class PendingCraftingJobsMixin {

    // AE2 has removed the pending job here. Virtual orders have no delivered stack to see in the terminal.
    @Inject(method = "jobStatus", at = @At(value = "INVOKE", target = "Lappeng/core/AEConfig;instance()Lappeng/core/AEConfig;"), cancellable = true)
    private static void dataEnergistics$notifyFinishedOrder(UUID id, AEKey what, long requestedAmount, long remainingAmount,
                                                            CraftingJobStatusPacket.Status status, CallbackInfo ci) {
        if (status != CraftingJobStatusPacket.Status.FINISHED || OrderPackageTarget.get().resolveMarkedTarget(what).isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && AEConfig.instance().isNotifyForFinishedCraftingJobs()) {
            minecraft.getToasts().addToast(new FinishedJobToast(what, requestedAmount));
        }
        ci.cancel();
    }
}
