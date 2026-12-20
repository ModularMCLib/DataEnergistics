package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketHandler;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import com.lowdragmc.lowdraglib2.utils.ByteBufUtil;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/** One clientbound LDLib2 packet with a registry-aware payload. Client code runs only on delivery. */
record PlatformUpdate<T>(String id, StreamCodec<RegistryFriendlyByteBuf, T> codec, Consumer<T> receive) implements RPCPacketHandler {

    void register() {
        RPCPacketDistributor.registerPacket(id, this);
    }

    void send(ServerPlayer player, T update) {
        RPCPacketDistributor.rpcToPlayer(player, id, update);
    }

    void track(ServerPlayer owner, T update) {
        RPCPacketDistributor.rpcToTracking(owner.serverLevel(), owner.chunkPosition(), id, update);
    }

    @Override
    public byte[] args2Bytes(Object... args) {
        return ByteBufUtil.writeCustomData(buffer -> codec.encode(buffer, payload(args)), Platform.getFrozenRegistry());
    }

    @Override
    public Object[] bytes2Args(byte[] bytes) {
        Object[] args = new Object[1];
        ByteBufUtil.readCustomData(bytes, buffer -> args[0] = codec.decode(buffer), Platform.getFrozenRegistry());
        return args;
    }

    @Override
    public void handler(RPCSender sender, Object... args) {
        if (sender.isServer()) receive.accept(payload(args));
    }

    // LDLib2 erases the single argument supplied by send/track or decoded by this packet's codec.
    @SuppressWarnings("unchecked")
    private T payload(Object[] args) {
        return (T) args[0];
    }
}
