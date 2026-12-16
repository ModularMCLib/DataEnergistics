package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.ExactExtractableStorage;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.UnlimitedExtractableStorage;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;

import net.minecraft.network.chat.Component;

import java.math.BigInteger;

/** Read-only TDS mount. Fail the replay if a planner thread ever touches the server inventory. */
record TrinityPlanningTestStorage(TrinityPlanningInventory stock, Thread owner)
        implements MEStorage, ExactExtractableStorage, UnlimitedExtractableStorage {

    @Override
    public Component getDescription() {
        return Component.literal("TDS");
    }

    @Override
    public BigInteger exactAvailable(AEKey key, IActionSource source) {
        if (Thread.currentThread() != owner) throw new AssertionError("Off-thread stock probe");
        return stock.finiteAmount(key);
    }

    @Override
    public boolean supportsUnlimitedExtraction(AEKey key, IActionSource source) {
        if (Thread.currentThread() != owner) throw new AssertionError("Off-thread unlimited probe");
        return stock.unlimited(key);
    }

    @Override
    public BigInteger extractExact(AEKey key, BigInteger amount, Actionable mode, IActionSource source) {
        throw new AssertionError("Planning must not extract stock");
    }

    @Override
    public BigInteger insertExact(AEKey key, BigInteger amount, Actionable mode, IActionSource source) {
        throw new AssertionError("Planning must not insert stock");
    }
}
