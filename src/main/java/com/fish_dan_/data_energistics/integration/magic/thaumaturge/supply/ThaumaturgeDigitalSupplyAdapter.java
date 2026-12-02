package com.fish_dan_.data_energistics.integration.magic.thaumaturge.supply;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorMode;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceAdapter;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyResourceDefinition;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferDirection;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyUnitConversion;
import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeVisKey;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.content.aura.node.BlockEntityNode;
import com.leclowndu93150.thaumaturge.content.device.BlockEntityVisGenerator;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.EnumSet;

/** Moves native essentia at linked ports and keeps chunk Vis distinct from node centivis. */
@NullMarked
public final class ThaumaturgeDigitalSupplyAdapter implements DigitalSupplyInterfaceAdapter {

    private static final int CENTIVIS_PER_VIS = ThaumaturgeVisKey.CENTIVIS_PER_VIS;
    private static final int AURA_TRANSFER_LIMIT = CENTIVIS_PER_VIS;
    private static final ObjectList<DigitalSupplyResourceDefinition> RESOURCES = createResources();

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("thaumaturge_digital_supply");
    }

    @Override
    public ObjectList<DigitalSupplyResourceDefinition> resources() {
        return RESOURCES;
    }

    @Override
    public boolean supports(DigitalSupplyInterfaceTarget target) {
        return target.networkStorage() != null;
    }

    @Override
    public void tick(DigitalSupplyInterfaceTarget target, DigitalSupplyTransferContext transfer) {
        var links = target.links();
        var level = (ServerLevel) target.level();
        LongOpenHashSet nodes = new LongOpenHashSet();
        var auraChunks = new Long2ObjectOpenHashMap<ConnectorMode>();
        long localChunk = ChunkPos.asLong(target.position());
        for (var link : links.bindings()) {
            if (!links.isOnline(link)) continue;

            BlockPos pos = link.position();
            var entity = level.getBlockEntity(pos);
            EssentiaLinkTransfer.tick(level, link, entity, transfer);
            if (entity instanceof BlockEntityNode node && link.mode().supportsPull() && node.isEnergized() && nodes.add(pos.asLong())) {
                pullNode(node, transfer);
            }
            if (entity instanceof BlockEntityVisGenerator || level.getBlockState(pos).is(TTBlocks.ARCANE_WORKBENCH.get())) {
                long linkedChunk = ChunkPos.asLong(pos);
                if (linkedChunk != localChunk || link.mode() != ConnectorMode.BOTH) {
                    auraChunks.merge(linkedChunk, link.mode(), (first, second) -> first == second ? first : ConnectorMode.BOTH);
                }
            }
        }
        auraChunks.putIfAbsent(localChunk, target.connectorEndpoint().mode());
        for (var entry : auraChunks.long2ObjectEntrySet()) {
            var pos = new ChunkPos(entry.getLongKey()).getMiddleBlockPosition(target.position().getY());
            var mode = entry.getValue();
            transferAura(level, pos, mode.supportsInput(), mode.supportsPull(), transfer);
        }
    }

    private static void pullNode(BlockEntityNode node, DigitalSupplyTransferContext transfer) {
        var source = node.relaySource();
        for (int i = 0; i < TTAspects.PRIMALS.size(); i++) {
            var primal = TTAspects.PRIMALS.get(i);
            var key = ThaumaturgeVisKey.PRIMALS.get(i);
            int available = source.availableCentivis(primal);
            int receivable = (int) transfer.simulateNetworkInsert(key, available);
            if (receivable == 0) continue;
            try (var transaction = Transaction.openRoot()) {
                int drained = source.drainCentivis(primal, receivable, transaction);
                long inserted = transfer.commitNetworkInsert(key, drained);
                if (inserted == drained) {
                    transaction.commit();
                } else if (transfer.commitNetworkExtract(key, inserted) != inserted) {
                    throw new IllegalStateException("Could not reverse partial node Vis insertion at " + node.getBlockPos());
                }
            }
        }
    }

    private static void transferAura(Level level, BlockPos pos, boolean send, boolean pull, DigitalSupplyTransferContext transfer) {
        float vis = AuraHelper.getVis(level, pos);
        float base = AuraHelper.getAuraBase(level, pos);
        if (pull && (!send || vis > base * 0.7F)) {
            int amount = centivis(send ? vis - base * 0.7F : vis);
            transfer.targetToNetwork(ThaumaturgeVisKey.AURA, amount, DigitalSupplyTransferContext.NativeTransfer.reversible(
                    (offered, simulate) -> {
                        if (!simulate) AuraHelper.drainVis(level, pos, offered / (float) CENTIVIS_PER_VIS, false);
                        return offered;
                    }, restored -> {
                        AuraHelper.addVis(level, pos, restored / (float) CENTIVIS_PER_VIS);
                        return restored;
                    }));
        } else if (send && (!pull || vis < base * 0.45F)) {
            float room = AuraHelper.capacityRemaining(level, pos);
            int amount = centivis(pull ? Math.min(base * 0.7F - vis, room) : room);
            transfer.networkToTarget(ThaumaturgeVisKey.AURA, amount, (offered, simulate) -> {
                if (!simulate) AuraHelper.addVis(level, pos, offered / (float) CENTIVIS_PER_VIS);
                return offered;
            });
        }
    }

    private static int centivis(float vis) {
        return Math.clamp((int) (vis * CENTIVIS_PER_VIS), 0, AURA_TRANSFER_LIMIT);
    }

    private static ObjectList<DigitalSupplyResourceDefinition> createResources() {
        ObjectArrayList<DigitalSupplyResourceDefinition> resources = new ObjectArrayList<>(7);
        resources.add(new DigitalSupplyResourceDefinition(ThaumaturgeVisKey.AURA.getId(), ThaumaturgeVisKey.AURA, ThaumaturgeVisKey.AURA.getDisplayName(),
                DigitalSupplyUnitConversion.IDENTITY, false, EnumSet.allOf(DigitalSupplyTransferDirection.class)));
        for (var key : ThaumaturgeVisKey.PRIMALS) {
            resources.add(new DigitalSupplyResourceDefinition(key.getId(), key, key.getDisplayName(),
                    DigitalSupplyUnitConversion.IDENTITY, false, EnumSet.allOf(DigitalSupplyTransferDirection.class)));
        }
        return new ObjectImmutableList<>(resources);
    }
}
