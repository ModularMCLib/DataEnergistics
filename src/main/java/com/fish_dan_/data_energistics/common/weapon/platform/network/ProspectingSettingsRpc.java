package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.ProspectingFilters;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.ProspectingFilters.Entry;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Optional;

/** Only the server can resolve a player-entered block or tag against the current filter row. */
public final class ProspectingSettingsRpc {

    public static final String FILTER = "data_energistics:weapon_platform_ore_filter";

    private ProspectingSettingsRpc() {}

    public enum Edit {
        ADD,
        REMOVE,
        BLOCK,
        TAG
    }

    @RPCPacket(FILTER)
    public static void filter(RPCSender sender, int index, Edit edit, String value) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        if (runtime == null || !runtime.inventory.upgrades().unlocks.has(PlatformAbility.PROSPECTING)) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_PROSPECTING, ProspectingFilters.DEFAULT).entries();
        if (edit == Edit.ADD) {
            if (current.size() >= ProspectingFilters.MAX_ROWS) return;
        } else if (index < 0 || index >= current.size()) return;

        var rows = new ObjectArrayList<>(current);
        switch (edit) {
            case ADD -> rows.add(ProspectingFilters.EMPTY);
            case REMOVE -> rows.remove(index);
            case BLOCK, TAG -> {
                var previous = rows.get(index);
                boolean block = edit == Edit.BLOCK;
                if (block ? previous.tag().isPresent() : previous.block().isPresent()) return;
                if (value.isEmpty()) rows.set(index, ProspectingFilters.EMPTY);
                else {
                    if (value.length() > 256) return;
                    var id = ResourceLocation.tryParse(value);
                    if (id == null) return;
                    if (block ? !BuiltInRegistries.BLOCK.containsKey(id) : BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id)).isEmpty()) return;
                    rows.set(index, block ? new Entry(Optional.of(id), Optional.empty()) : new Entry(Optional.empty(), Optional.of(id)));
                }
            }
        }
        runtime.platform.set(DEDataComponents.PLATFORM_PROSPECTING, new ProspectingFilters(rows));
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }
}
