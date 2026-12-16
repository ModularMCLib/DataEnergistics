package com.fish_dan_.data_energistics.integration.ae.ae2.grid;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityAvailableAmount;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

/**
 * Internal access to AE2 network storage that transfers from concrete finite mounts without routing extraction
 * through the aggregate inventory.
 */
public interface FiniteNetworkStorageAccess {

    /**
     * Returns a monotonically increasing revision for mount and unmount requests on this network storage.
     */
    long data_energistics$storageStructureRevision();

    /**
     * Captures one exact key across concrete mounts, preserving finite BigInteger totals and explicit unlimited
     * sources. The action source participates in every mount-level extraction simulation.
     */
    TrinityAvailableAmount data_energistics$exactAvailability(AEKey what, IActionSource source);

    /**
     * Checks explicit unlimited supply for this key and action source on the server thread during reservation.
     * Does not extract or grant permission for later operations. Mount failures propagate to the transaction.
     */
    default boolean data_energistics$hasUnlimitedSource(AEKey what, IActionSource source) {
        return data_energistics$exactAvailability(what, source).unlimited();
    }

    /** Shares only ordinary mount listings within one synchronous capture, never extraction permissions. */
    default TrinityAvailableAmount data_energistics$exactAvailability(AEKey what, IActionSource source,
                                                                      @Nullable MountListings listings) {
        return data_energistics$exactAvailability(what, source);
    }

    /** One capture's positive reports, indexed by mount identity and restricted to requested physical keys. */
    final class MountListings {

        private final ObjectCollection<AEKey> keys;
        private final Reference2ObjectOpenHashMap<MEStorage, Object2LongOpenHashMap<AEKey>> reports = new Reference2ObjectOpenHashMap<>();
        private long revision;

        public MountListings(ObjectCollection<AEKey> keys) {
            this.keys = keys;
        }

        /** Mount changes can happen even during a simulation. Re-read the affected view after any such change. */
        public long reported(MEStorage mount, AEKey key, long currentRevision, KeyCounter scratch) {
            if (this.revision != currentRevision) {
                this.reports.clear();
                this.revision = currentRevision;
            }
            var report = this.reports.get(mount);
            if (report == null) {
                scratch.clear();
                mount.getAvailableStacks(scratch);
                report = new Object2LongOpenHashMap<>(0);
                for (AEKey requested : this.keys) {
                    long amount = scratch.get(requested);
                    if (amount > 0L) {
                        report.put(requested, amount);
                    }
                }
                this.reports.put(mount, report);
            }
            return report.getLong(key);
        }
    }

    /**
     * Transfers at most {@code amount} from concrete mounts in AE2's normal extraction order.
     *
     * <p>
     * Mounts implementing {@link UnlimitedExtractableStorage} for the requested key are skipped. Finite mounts remain
     * eligible even when their reported amount equals an integer sentinel value.
     * </p>
     */
    FiniteTransferResult data_energistics$transferFinite(AEKey what,
                                                         long amount,
                                                         IActionSource source,
                                                         FiniteTransferTarget target);

    /** Destination participating in the simulate-then-commit transfer transaction. */
    interface FiniteTransferTarget {

        /** Returns how much of the offered amount can currently be accepted. */
        long simulateInsert(AEKey what, long amount);

        /** Commits insertion and returns the amount actually accepted. */
        long insert(AEKey what, long amount);
    }

    /**
     * Exact operation totals. A result is consistent only when every planned extraction reached the target or was
     * restored to its original concrete source.
     */
    record FiniteTransferResult(long transferred,
                                long plannedSourceExtraction,
                                long sourceExtracted,
                                long targetAccepted,
                                long sourceRollback,
                                long sourceRollbackAccepted,
                                int skippedInfiniteSources,
                                boolean retrySuggested) {

        public boolean consistent() {
            return this.plannedSourceExtraction == this.sourceExtracted &&
                    this.sourceExtracted == this.targetAccepted + this.sourceRollback &&
                    this.sourceRollback == this.sourceRollbackAccepted &&
                    this.transferred == this.targetAccepted;
        }
    }
}
