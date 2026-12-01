package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeVisKey;

import net.minecraft.resources.ResourceKey;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.IVisRelaySource;
import com.leclowndu93150.thaumaturge.api.transaction.SnapshotJournal;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import org.jspecify.annotations.NullMarked;

/** A native relay source backed by the interface's AE network. All amounts are centivis. */
@NullMarked
record NetworkVisSource(DigitalSupplyInterfaceTarget target) implements IVisRelaySource {

    @Override
    public boolean canSupply() {
        return this.target.connectorEndpoint().mode().supportsInput() && this.target.networkStorage() != null;
    }

    @Override
    public int availableCentivis(ResourceKey<IAspect> primal) {
        var key = ThaumaturgeVisKey.forPrimal(primal);
        return key == null || !canSupply() ? 0 : (int) this.target.transferContext().simulateNetworkExtract(key, Integer.MAX_VALUE);
    }

    @Override
    public int drainCentivis(ResourceKey<IAspect> primal, int amount, TransactionContext transaction) {
        var key = ThaumaturgeVisKey.forPrimal(primal);
        if (key == null || amount <= 0 || !canSupply()) return 0;
        var payment = new VisPayment(this.target.transferContext(), key);
        payment.updateSnapshots(transaction);
        payment.paid = payment.transfer.commitNetworkExtract(key, amount);
        return (int) payment.paid;
    }

    private static final class VisPayment extends SnapshotJournal<Long> {

        private final DigitalSupplyTransferContext transfer;
        private final ThaumaturgeVisKey key;
        private long paid;

        private VisPayment(DigitalSupplyTransferContext transfer, ThaumaturgeVisKey key) {
            this.transfer = transfer;
            this.key = key;
        }

        @Override
        protected Long createSnapshot() {
            return this.paid;
        }

        @Override
        protected void revertToSnapshot(Long original) {
            long refund = this.paid - original;
            if (this.transfer.commitNetworkInsert(this.key, refund) != refund) {
                throw new IllegalStateException("Could not restore " + refund + " centivis to the ME network");
            }
        }
    }
}
