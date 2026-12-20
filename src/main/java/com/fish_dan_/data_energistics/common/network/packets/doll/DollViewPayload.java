package com.fish_dan_.data_energistics.common.network.packets.doll;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DollViewPayload(int menuId, DollHost.View view) implements CustomPacketPayload {

    public static final Type<DollViewPayload> TYPE = new Type<>(Data_Energistics.id("doll_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DollViewPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DollViewPayload::menuId,
            DollHost.View.STREAM_CODEC, DollViewPayload::view,
            DollViewPayload::new);

    public static void handle(DollViewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof DollMenu menu && menu.containerId == payload.menuId()) {
                menu.receive(payload.view());
            }
        });
    }

    @Override
    public Type<DollViewPayload> type() {
        return TYPE;
    }
}
