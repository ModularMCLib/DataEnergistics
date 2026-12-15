package com.fish_dan_.data_energistics.core.mixins.normal.appeng.me.storage;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityAvailableAmount;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.ExactExtractableStorage;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.ExactNetworkStorageAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.FiniteNetworkStorageAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.grid.UnlimitedExtractableStorage;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.SaturatingKeyCounter;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.SaturatingKeyCounterBridge;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.me.storage.NetworkStorage;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.math.BigInteger;
import java.util.List;
import java.util.NavigableMap;
import java.util.function.BiConsumer;

/** Prevents mounted AE storage totals from wrapping past {@link Long#MAX_VALUE}. */
@Mixin(NetworkStorage.class)
@NullMarked
public abstract class NetworkStorageMixin implements FiniteNetworkStorageAccess, ExactNetworkStorageAccess {

    @Shadow
    private boolean mountsInUse;

    @Shadow
    @Final
    private NavigableMap<Integer, List<MEStorage>> priorityInventory;

    @Unique
    private long dataEnergistics$storageStructureRevision;

    @Unique
    private final KeyCounter dataEnergistics$storageContribution = new KeyCounter();

    @Shadow
    private boolean isQueuedForRemoval(MEStorage inventory) {
        throw new AssertionError();
    }

    @Shadow
    private void flushQueuedOperations() {
        throw new AssertionError();
    }

    @Inject(method = "mount", at = @At("RETURN"))
    private void dataEnergistics$recordMount(int priority, MEStorage inventory, CallbackInfo callbackInfo) {
        this.dataEnergistics$storageStructureRevision++;
    }

    @Inject(method = "unmount", at = @At("RETURN"))
    private void dataEnergistics$recordUnmount(MEStorage inventory, CallbackInfo callbackInfo) {
        this.dataEnergistics$storageStructureRevision++;
    }

    @Override
    public long data_energistics$storageStructureRevision() {
        return this.dataEnergistics$storageStructureRevision;
    }

    @Override
    public BigInteger data_energistics$extractExact(AEKey key, BigInteger amount, IActionSource source,
                                                    BiConsumer<ExactExtractableStorage, BigInteger> received) {
        if (this.mountsInUse) {
            return BigInteger.ZERO;
        }
        BigInteger remaining = amount;
        this.mountsInUse = true;
        try {
            for (var inventories : this.priorityInventory.descendingMap().values()) {
                for (MEStorage inventory : inventories) {
                    if (this.isQueuedForRemoval(inventory) || !(inventory instanceof ExactExtractableStorage exact)) {
                        continue;
                    }
                    BigInteger extracted = exact.extractExact(key, remaining, Actionable.MODULATE, source);
                    if (extracted.signum() > 0) {
                        received.accept(exact, extracted);
                        remaining = remaining.subtract(extracted);
                        if (remaining.signum() == 0) {
                            return amount;
                        }
                    }
                }
            }
        } finally {
            this.mountsInUse = false;
            this.flushQueuedOperations();
        }
        return amount.subtract(remaining);
    }

    @Override
    public boolean data_energistics$hasUnlimitedSource(AEKey what, IActionSource source) {
        if (this.mountsInUse) {
            throw new IllegalStateException("AE network mounts are already in use during unlimited supply check");
        }
        this.mountsInUse = true;
        try {
            for (var inventories : this.priorityInventory.descendingMap().values()) {
                for (MEStorage inventory : inventories) {
                    if (inventory instanceof UnlimitedExtractableStorage unlimited &&
                            !this.isQueuedForRemoval(inventory) && unlimited.supportsUnlimitedExtraction(what, source)) {
                        return true;
                    }
                }
            }
            return false;
        } finally {
            this.mountsInUse = false;
            this.flushQueuedOperations();
        }
    }

    @Override
    public TrinityAvailableAmount data_energistics$exactAvailability(AEKey what, IActionSource source) {
        return data_energistics$exactAvailability(what, source, null);
    }

    @Override
    public TrinityAvailableAmount data_energistics$exactAvailability(AEKey what, IActionSource source,
                                                                     @Nullable MountListings listings) {
        if (this.mountsInUse) {
            throw new IllegalStateException("AE network mounts are already in use during exact inventory capture");
        }
        BigInteger finite = BigInteger.ZERO;
        this.mountsInUse = true;
        try {
            for (var inventories : this.priorityInventory.descendingMap().values()) {
                for (MEStorage inventory : inventories) {
                    if (this.isQueuedForRemoval(inventory)) {
                        continue;
                    }
                    if (inventory instanceof UnlimitedExtractableStorage unlimited &&
                            unlimited.supportsUnlimitedExtraction(what, source)) {
                        return TrinityAvailableAmount.Unlimited.INSTANCE;
                    }
                    if (inventory instanceof ExactExtractableStorage exact) {
                        BigInteger amount = exact.exactAvailable(what, source);
                        if (amount.signum() < 0) {
                            throw new IllegalStateException("AE storage returned a negative exact availability");
                        }
                        finite = finite.add(amount);
                        continue;
                    }
                    long reported;
                    if (listings == null) {
                        this.dataEnergistics$storageContribution.clear();
                        inventory.getAvailableStacks(this.dataEnergistics$storageContribution);
                        reported = this.dataEnergistics$storageContribution.get(what);
                    } else {
                        reported = listings.reported(inventory, what, this.dataEnergistics$storageStructureRevision,
                                this.dataEnergistics$storageContribution);
                    }
                    if (reported <= 0L) {
                        continue;
                    }
                    long simulated = inventory.extract(what, reported, Actionable.SIMULATE, source);
                    if (simulated < 0L || simulated > reported) {
                        throw new IllegalStateException("AE storage returned an invalid simulated extraction amount");
                    }
                    finite = finite.add(BigInteger.valueOf(simulated));
                }
            }
        } finally {
            this.mountsInUse = false;
            this.flushQueuedOperations();
        }
        return new TrinityAvailableAmount.Finite(finite);
    }

    @Override
    public FiniteTransferResult data_energistics$transferFinite(AEKey what,
                                                                long amount,
                                                                IActionSource source,
                                                                FiniteTransferTarget target) {
        MEStorage.checkPreconditions(what, amount, Actionable.MODULATE, source);
        if (this.mountsInUse) {
            return new FiniteTransferResult(0L, 0L, 0L, 0L, 0L, 0L, 0, true);
        }

        long transferred = 0L;
        long plannedSourceExtraction = 0L;
        long sourceExtracted = 0L;
        long targetAccepted = 0L;
        long sourceRollback = 0L;
        long sourceRollbackAccepted = 0L;
        int skippedInfiniteSources = 0;
        boolean retrySuggested = false;

        this.mountsInUse = true;
        try {
            extraction:
            for (var inventories : this.priorityInventory.descendingMap().values()) {
                for (MEStorage inventory : inventories) {
                    if (this.isQueuedForRemoval(inventory)) {
                        continue;
                    }
                    if (inventory instanceof UnlimitedExtractableStorage unlimited &&
                            unlimited.supportsUnlimitedExtraction(what, source)) {
                        skippedInfiniteSources++;
                        continue;
                    }
                    this.dataEnergistics$storageContribution.clear();
                    inventory.getAvailableStacks(this.dataEnergistics$storageContribution);
                    long reportedAmount = this.dataEnergistics$storageContribution.get(what);
                    if (reportedAmount <= 0L) {
                        continue;
                    }

                    long remaining = amount - transferred;
                    long extractionLimit = Math.min(remaining, reportedAmount);
                    long simulatedExtraction = inventory.extract(
                            what,
                            extractionLimit,
                            Actionable.SIMULATE,
                            source);
                    if (simulatedExtraction <= 0L) {
                        continue;
                    }

                    long simulatedTargetInsert = target.simulateInsert(what, simulatedExtraction);
                    if (simulatedTargetInsert <= 0L) {
                        break extraction;
                    }

                    long planned = Math.min(simulatedExtraction, simulatedTargetInsert);
                    plannedSourceExtraction += planned;
                    long extracted = inventory.extract(what, planned, Actionable.MODULATE, source);
                    sourceExtracted += extracted;
                    if (extracted != planned) {
                        long restored = dataEnergistics$rollback(inventory, what, extracted, source);
                        sourceRollback += extracted;
                        sourceRollbackAccepted += restored;
                        retrySuggested = true;
                        break extraction;
                    }

                    long accepted;
                    try {
                        accepted = target.insert(what, extracted);
                    } catch (RuntimeException exception) {
                        long restored = dataEnergistics$rollback(inventory, what, extracted, source);
                        if (restored != extracted) {
                            exception.addSuppressed(new IllegalStateException(
                                    "Finite network transfer restored " + restored + " of " + extracted +
                                            " to its concrete source"));
                        }
                        throw exception;
                    }
                    targetAccepted += accepted;
                    if (accepted != extracted) {
                        long rollbackAmount = accepted < 0L || accepted > extracted ? extracted : extracted - accepted;
                        long restored = dataEnergistics$rollback(inventory, what, rollbackAmount, source);
                        sourceRollback += rollbackAmount;
                        sourceRollbackAccepted += restored;
                        if (accepted > 0L && accepted <= extracted) {
                            transferred += accepted;
                        }
                        retrySuggested = true;
                        break extraction;
                    }

                    transferred += accepted;
                    if (transferred >= amount) {
                        retrySuggested = true;
                        break extraction;
                    }
                }
            }
        } finally {
            this.mountsInUse = false;
            this.flushQueuedOperations();
        }

        return new FiniteTransferResult(
                transferred,
                plannedSourceExtraction,
                sourceExtracted,
                targetAccepted,
                sourceRollback,
                sourceRollbackAccepted,
                skippedInfiniteSources,
                retrySuggested);
    }

    @Unique
    private static long dataEnergistics$rollback(MEStorage sourceStorage,
                                                 AEKey what,
                                                 long amount,
                                                 IActionSource source) {
        if (amount <= 0L) {
            return 0L;
        }
        return sourceStorage.insert(what, amount, Actionable.MODULATE, source);
    }

    @WrapOperation(
                   method = "getAvailableStacks",
                   at = @At(
                            value = "INVOKE",
                            target = "Lappeng/api/storage/MEStorage;getAvailableStacks(Lappeng/api/stacks/KeyCounter;)V"))
    private void dataEnergistics$mergeAvailableStacks(MEStorage storage, KeyCounter total, Operation<Void> original) {
        if ((Object) total instanceof SaturatingKeyCounterBridge bridge) {
            bridge.dataEnergistics$beginSaturatingMerge();
            try {
                original.call(storage, total);
            } finally {
                bridge.dataEnergistics$endSaturatingMerge();
            }
            return;
        }

        this.dataEnergistics$storageContribution.clear();
        original.call(storage, this.dataEnergistics$storageContribution);
        SaturatingKeyCounter.merge(total, this.dataEnergistics$storageContribution);
    }
}
