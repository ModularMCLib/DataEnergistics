package com.fish_dan_.data_energistics.integration.ae.ae2.digitalsupply;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;

import appeng.api.stacks.AEFluidKey;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluids;

import org.jspecify.annotations.NullMarked;

/** Transfers ordinary ME water to a native endpoint and reports rollback failures at that endpoint. */
@NullMarked
public final class DigitalSupplyWater {

    private static final AEFluidKey KEY = AEFluidKey.of(Fluids.WATER);

    private DigitalSupplyWater() {}

    public static void supply(DigitalSupplyTransferContext transfer, BlockPos position, long requested,
                              DigitalSupplyTransferContext.NativeTransfer endpoint) {
        var result = transfer.networkToTarget(KEY, requested, endpoint);
        if (!result.completed()) {
            throw new IllegalStateException("Could not restore unaccepted water from " + position + " to the ME network");
        }
    }
}
