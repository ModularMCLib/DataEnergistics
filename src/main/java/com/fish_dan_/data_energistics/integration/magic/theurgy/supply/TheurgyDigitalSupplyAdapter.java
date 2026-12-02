package com.fish_dan_.data_energistics.integration.magic.theurgy.supply;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceAdapter;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyResourceDefinition;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferDirection;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyUnitConversion;
import com.fish_dan_.data_energistics.integration.magic.theurgy.key.MercuryFluxKey;

import net.minecraft.resources.ResourceLocation;

import com.klikli_dev.theurgy.content.apparatus.mercurycatalyst.MercuryCatalystBlockEntity;
import com.klikli_dev.theurgy.registry.CapabilityRegistry;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.EnumSet;

/** Extracts Mercury Flux from native catalysts and supplies native Mercury Flux receivers. */
@NullMarked
public final class TheurgyDigitalSupplyAdapter implements DigitalSupplyInterfaceAdapter {

    private static final ObjectList<DigitalSupplyResourceDefinition> RESOURCES = ObjectList.of(
            new DigitalSupplyResourceDefinition(MercuryFluxKey.ID, MercuryFluxKey.INSTANCE,
                    MercuryFluxKey.INSTANCE.getDisplayName(), DigitalSupplyUnitConversion.IDENTITY, false,
                    EnumSet.allOf(DigitalSupplyTransferDirection.class)));

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("theurgy_digital_supply");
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
        var level = target.level();
        var links = target.links();
        var transferred = new LongOpenHashSet();
        for (var link : links.bindings()) {
            var position = link.position();
            if (!links.isOnline(link) || transferred.contains(position.asLong())) continue;
            var storage = level.getCapability(CapabilityRegistry.MERCURY_FLUX_HANDLER, position, link.side());
            if (storage == null) continue;

            DigitalSupplyTransferContext.TransferResult result;
            if (level.getBlockEntity(position) instanceof MercuryCatalystBlockEntity) {
                if (!link.mode().supportsPull() || !storage.canExtract()) continue;
                result = transfer.targetToNetwork(MercuryFluxKey.INSTANCE, storage.getEnergyStored(),
                        DigitalSupplyTransferContext.NativeTransfer.reversible(
                                (amount, simulate) -> simulate ? amount : storage.extractEnergy(Math.toIntExact(amount), false),
                                amount -> storage.receiveEnergy(Math.toIntExact(amount), false)));
            } else {
                if (!link.mode().supportsInput() || !storage.canReceive()) continue;
                int room = storage.getMaxEnergyStored() - storage.getEnergyStored();
                result = transfer.networkToTarget(MercuryFluxKey.INSTANCE, room,
                        (amount, simulate) -> simulate ? amount : storage.receiveEnergy(Math.toIntExact(amount), false));
            }

            if (!result.completed()) throw new IllegalStateException("Could not restore untransferred Mercury Flux at " + position);
            transferred.add(position.asLong());
        }
    }
}
