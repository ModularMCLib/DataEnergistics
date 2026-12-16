package com.fish_dan_.data_energistics.integration.ae.neoecoae.storage;

import net.minecraft.world.item.Item;

import cn.dancingsnow.neoecoae.api.storage.IBasicECOCellItem;
import cn.dancingsnow.neoecoae.integration.ae2omnicells.OmniLongCapacityProvider;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MatrixExpansion {

    private MatrixExpansion() {}

    /** Bulk, infinite resource and digital singularity matrices use Long.MAX_VALUE as their unbounded sentinel. */
    public static boolean hasFiniteCapacity(Item item) {
        long bytes = switch (item) {
            case IBasicECOCellItem cell -> cell.getBytes();
            case OmniLongCapacityProvider omni -> omni.getOmniTotalBytes();
            default -> 0L;
        };
        return bytes > 0 && bytes < Long.MAX_VALUE;
    }
}
