package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import net.minecraft.core.Holder;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectSource;
import org.jspecify.annotations.NullMarked;

/** Lets nearby native infusion recipes draw their requested essentia from the online grid. */
@NullMarked
record NetworkEssentiaSource(DigitalSupplyInterfaceTarget target) implements IAspectSource {

    @Override
    public AspectList getAspects() {
        return AspectList.EMPTY;
    }

    @Override
    public void setAspects(AspectList aspects) {
        throw new UnsupportedOperationException("The ME network cannot be replaced through an aspect container");
    }

    @Override
    public int amountOf(Holder<IAspect> aspect) {
        var key = ThaumaturgeEssentiaKeys.of(aspect);
        return key == null ? 0 : (int) this.target.transferContext().simulateNetworkExtract(key, Integer.MAX_VALUE);
    }

    @Override
    public boolean accepts(Holder<IAspect> aspect) {
        return false;
    }

    @Override
    public int fill(Holder<IAspect> aspect, int amount) {
        return amount;
    }

    @Override
    public boolean drain(Holder<IAspect> aspect, int amount) {
        var key = ThaumaturgeEssentiaKeys.of(aspect);
        if (key == null || amount <= 0) return false;

        var transfer = this.target.transferContext();
        if (transfer.simulateNetworkExtract(key, amount) != amount) return false;
        long removed = transfer.commitNetworkExtract(key, amount);
        if (removed == amount) return true;
        if (transfer.commitNetworkInsert(key, removed) != removed) {
            throw new IllegalStateException("Could not restore essentia for infusion at " + this.target.position());
        }
        return false;
    }

    @Override
    public boolean isBlocked() {
        return !this.target.connectorEndpoint().mode().supportsInput() || this.target.networkStorage() == null;
    }
}
