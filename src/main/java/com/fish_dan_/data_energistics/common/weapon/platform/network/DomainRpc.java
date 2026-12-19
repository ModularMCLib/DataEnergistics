package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.client.weapon.platform.DomainClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.DomainVisualSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.StasisDomain;

import net.minecraft.server.MinecraftServer;

import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.UUID;

public final class DomainRpc {

    private static final PlatformUpdate<DomainVisualSnapshot> SNAPSHOT = new PlatformUpdate<>("data_energistics:stasis_domains",
            DomainVisualSnapshot.STREAM_CODEC, snapshot -> DomainClientState.accept(snapshot));

    private DomainRpc() {}

    static void register() {
        SNAPSHOT.register();
    }

    public static void push(MinecraftServer server, ObjectList<StasisDomain> domains) {
        var exemptions = new ObjectOpenHashSet<UUID>();
        for (var player : server.getPlayerList().getPlayers()) if (player.isCreative() || player.isSpectator() || player.hasPermissions(2)) exemptions.add(player.getUUID());
        var snapshot = new DomainVisualSnapshot(domains, exemptions);
        for (var player : server.getPlayerList().getPlayers()) SNAPSHOT.send(player, snapshot);
    }
}
