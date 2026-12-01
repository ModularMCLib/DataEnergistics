package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.api.registry.connector.ConnectorLink;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorMode;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import net.minecraft.core.Direction;
import net.minecraft.core.Holder;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaAccess;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import org.jspecify.annotations.NullMarked;

@NullMarked
final class EssentiaLinkTransfer {

    private static final int TRANSFER_SUCTION = 128;

    private EssentiaLinkTransfer() {}

    static void tick(DigitalSupplyInterfaceTarget target, ConnectorLink link, DigitalSupplyTransferContext transfer) {
        var level = target.level();
        var side = link.side();
        var conduit = EssentiaAccess.conduit(level, link.position(), side);
        if (conduit == null || !conduit.connectsOn(side)) return;

        var pull = conduit.pull(side);
        if (link.mode().supportsInput() && conduit.receivesOn(side) && pull.isActive()) {
            var requested = pull.aspect();
            if (requested != null) {
                send(transfer, conduit, side, requested);
            } else {
                // An unfiltered connection can accept any aspect that its native port reports room for.
                var aspects = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).holders().iterator();
                while (aspects.hasNext()) {
                    var candidate = aspects.next();
                    if (send(transfer, conduit, side, candidate)) break;
                }
            }
        } else if (link.mode().supportsPull() && conduit.releasesOn(side) && TRANSFER_SUCTION >= conduit.pullThreshold() && TRANSFER_SUCTION > pull.strength() && (link.mode() == ConnectorMode.PULL || !conduit.receivesOn(side) || conduit.pullThreshold() == 0)) {
            var held = conduit.heldAspect(side);
            if (held == null || conduit.heldAmount(side) <= 0) return;
            var key = ThaumaturgeEssentiaKeys.of(held);
            if (key == null || transfer.simulateNetworkInsert(key, 1) == 0) return;

            var storage = level.getCapability(EssentiaCapabilities.STORAGE, link.position(), side);
            if (storage != null) {
                // Native output-only storages such as alembics can roll back without accepting insertion.
                try (var transaction = Transaction.openRoot()) {
                    if (storage.extract(held, 1, transaction) == 1 && transfer.commitNetworkInsert(key, 1) == 1) {
                        transaction.commit();
                    }
                }
            } else {
                // An output-only conduit can refuse insertion, so undo a failed extraction on the ME side.
                if (conduit.extract(held, 1, side, true) != 1 || transfer.commitNetworkInsert(key, 1) != 1) return;
                if (conduit.extract(held, 1, side, false) == 0 && transfer.commitNetworkExtract(key, 1) != 1) {
                    throw new IllegalStateException("Could not reverse essentia insertion from " + link.position() + " on " + side);
                }
            }
        }
    }

    private static boolean send(DigitalSupplyTransferContext transfer, IEssentiaConduit conduit, Direction side, Holder<IAspect> aspect) {
        if (conduit.roomFor(aspect, side) == 0) return false;
        var key = ThaumaturgeEssentiaKeys.of(aspect);
        if (key == null) return false;
        var result = transfer.networkToTarget(key, 1, (amount, simulate) -> conduit.insert(aspect, (int) amount, side, simulate));
        if (!result.completed()) throw new IllegalStateException("Could not return unaccepted essentia " + key.getId() + " to the ME network");
        return result.transferred() > 0;
    }
}
