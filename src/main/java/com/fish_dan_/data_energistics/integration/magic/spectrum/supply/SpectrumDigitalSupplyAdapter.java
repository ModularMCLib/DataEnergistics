package com.fish_dan_.data_energistics.integration.magic.spectrum.supply;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorMode;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceAdapter;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyInterfaceTarget;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyResourceDefinition;
import com.fish_dan_.data_energistics.api.registry.digitalsupply.DigitalSupplyTransferContext;
import com.fish_dan_.data_energistics.integration.ae.ae2.key.ExperienceKey;
import com.fish_dan_.data_energistics.integration.magic.spectrum.key.SpectrumInkKey;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;

import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.blocks.ink.gen.InkGeneratorBlockEntity;
import de.dafuqs.spectrum.registries.SpectrumRegistries;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

/** Links Spectrum ports and the Enchanter's installed experience carrier to ordinary ME storage. */
@NullMarked
public final class SpectrumDigitalSupplyAdapter implements DigitalSupplyInterfaceAdapter {

    private static final int EXPERIENCE_SLOT = 1;

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("spectrum_digital_supply");
    }

    @Override
    public ObjectList<DigitalSupplyResourceDefinition> resources() {
        // Ink colors come from Spectrum's registry, and experience is an existing AE resource.
        return ObjectList.of();
    }

    @Override
    public boolean supports(DigitalSupplyInterfaceTarget target) {
        return target.networkStorage() != null;
    }

    @Override
    public void tick(DigitalSupplyInterfaceTarget target, DigitalSupplyTransferContext transfer) {
        var modes = new Long2ObjectLinkedOpenHashMap<ConnectorMode>();
        var links = target.links();
        for (var link : links.bindings()) {
            if (links.isOnline(link)) {
                modes.merge(link.position().asLong(), link.mode(), SpectrumDigitalSupplyAdapter::resolveMode);
            }
        }

        var level = target.level();
        var cursor = new BlockPos.MutableBlockPos();
        var endpoints = modes.long2ObjectEntrySet().fastIterator();
        while (endpoints.hasNext()) {
            var endpoint = endpoints.next();
            cursor.set(endpoint.getLongKey());
            var mode = endpoint.getValue();
            var entity = level.getBlockEntity(cursor);
            if (mode.supportsInput() && entity instanceof EnchanterBlockEntity enchanter) {
                fillExperience(level.registryAccess(), enchanter, transfer);
            }
            var ink = level.getCapability(InkCapabilities.BLOCK, cursor, null);
            if (ink != null) {
                boolean pull = mode == ConnectorMode.PULL || mode == ConnectorMode.BOTH && entity instanceof InkGeneratorBlockEntity;
                if (pull ? ink.canDrain(false) : ink.canFill()) transferInk(ink, transfer, pull);
            }
        }
    }

    private static ConnectorMode resolveMode(ConnectorMode left, ConnectorMode right) {
        if (left == ConnectorMode.BOTH) return right;
        if (right == ConnectorMode.BOTH || left == right) return left;
        return ConnectorMode.BOTH;
    }

    private static void transferInk(InkCapability ink, DigitalSupplyTransferContext transfer, boolean pull) {
        InkStorage storage = ink.getStorage();
        for (var color : SpectrumRegistries.INK_COLOR) {
            if (!storage.accepts(color)) continue;
            long amount = pull ? storage.getEnergy(color) : storage.getRoom(color);
            if (amount == 0) continue;
            var key = SpectrumInkKey.of(color);
            DigitalSupplyTransferContext.TransferResult result;
            if (pull) {
                result = transfer.targetToNetwork(key, amount, DigitalSupplyTransferContext.NativeTransfer.reversible(
                        (requested, simulate) -> simulate ? requested : storage.drainEnergy(color, requested),
                        requested -> requested - storage.addEnergy(color, requested)));
            } else {
                result = transfer.networkToTarget(key, amount,
                        (offered, simulate) -> simulate ? offered : offered - storage.addEnergy(color, offered));
            }
            if (result.transferred() > 0) ink.markDirty();
            if (!result.completed()) throw new IllegalStateException("Could not restore untransferred Spectrum ink " + color.getID());
        }
    }

    private static void fillExperience(HolderLookup.Provider registries, EnchanterBlockEntity enchanter,
                                       DigitalSupplyTransferContext transfer) {
        var stack = enchanter.getItem(EXPERIENCE_SLOT);
        if (!(stack.getItem() instanceof ExperienceStorageItem carrier)) return;
        int room = carrier.getMaxStoredExperience(registries, stack) - ExperienceStorageItem.getStoredExperience(stack);
        if (room <= 0) return;
        var result = transfer.networkToTarget(ExperienceKey.INSTANCE, room, (amount, simulate) -> {
            if (simulate) return amount;
            int offered = Math.toIntExact(amount);
            return offered - ExperienceStorageItem.addStoredExperience(registries, stack, offered);
        });
        if (result.transferred() > 0) {
            enchanter.setChanged();
            enchanter.updateInClientWorld();
        }
        if (!result.completed()) throw new IllegalStateException("Could not restore excess Enchanter experience at " + enchanter.getBlockPos());
    }
}
