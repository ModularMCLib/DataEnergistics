package com.fish_dan_.data_energistics.common.network.packets.doll;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DollActionPayload(int menuId, Action action, DollAppearance appearance) implements CustomPacketPayload {

    public static final Type<DollActionPayload> TYPE = new Type<>(Data_Energistics.id("doll_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DollActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DollActionPayload::menuId,
            Action.STREAM_CODEC, DollActionPayload::action,
            DollAppearance.STREAM_CODEC, DollActionPayload::appearance,
            DollActionPayload::new);

    public enum Action {

        ACTIVATION,
        LOCK,
        APPEARANCE,
        WANDER,
        WORK_AT_CRANK;

        private static final Action[] VALUES = values();
        private static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = ByteBufCodecs.VAR_INT
                .map(Action::byIndex, Action::ordinal).cast();

        private static Action byIndex(int index) {
            if (index < 0 || index >= VALUES.length) throw new IllegalArgumentException("Invalid doll action: " + index);
            return VALUES[index];
        }
    }

    public static void handle(DollActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof DollMenu menu && menu.containerId == payload.menuId()) {
                menu.perform(player, payload.action(), payload.appearance());
            }
        });
    }

    @Override
    public Type<DollActionPayload> type() {
        return TYPE;
    }
}
