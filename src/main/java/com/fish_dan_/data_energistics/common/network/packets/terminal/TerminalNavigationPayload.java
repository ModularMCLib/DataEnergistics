package com.fish_dan_.data_energistics.common.network.packets.terminal;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Locale;
import java.util.UUID;

/**
 * Orders native-menu transitions around the saved client screen without replacing its host menu with a copy.
 */
public record TerminalNavigationPayload(int hostContainerId, UUID sessionId, Phase phase)
        implements CustomPacketPayload {

    /** Preserve the existing lowercase wire identifiers for clients and servers on the same protocol. */
    public enum Phase {

        SUSPEND,
        SUSPEND_PROVIDER,
        RESUME,
        ABORT;

        private final String wireId = name().toLowerCase(Locale.ROOT);

        private static Phase decode(String id) {
            for (var phase : values()) {
                if (phase.wireId.equals(id)) return phase;
            }
            throw new IllegalArgumentException("Invalid terminal navigation phase");
        }
    }

    public static final Type<TerminalNavigationPayload> TYPE = new Type<>(Data_Energistics.id("terminal_navigation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalNavigationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalNavigationPayload::hostContainerId,
            UUIDUtil.STREAM_CODEC, TerminalNavigationPayload::sessionId,
            ByteBufCodecs.stringUtf8(16).map(Phase::decode, phase -> phase.wireId), TerminalNavigationPayload::phase,
            TerminalNavigationPayload::new);

    public TerminalNavigationPayload {
        if (hostContainerId < 0) throw new IllegalArgumentException("Invalid terminal host container id");
    }

    @Override
    public Type<TerminalNavigationPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalNavigationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TerminalOverlayClient.navigation(payload.hostContainerId(), payload.sessionId(), payload.phase()));
    }
}
