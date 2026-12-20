package com.fish_dan_.data_energistics.common.network.packets.crank;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodInteraction;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CrankRodInteractPayload(BlockPos pos, boolean offHand) implements CustomPacketPayload {

    public static final Type<CrankRodInteractPayload> TYPE = new Type<>(Data_Energistics.id("crank_rod_interact"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrankRodInteractPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CrankRodInteractPayload::pos,
            ByteBufCodecs.BOOL, CrankRodInteractPayload::offHand,
            CrankRodInteractPayload::new);

    @Override
    public Type<CrankRodInteractPayload> type() {
        return TYPE;
    }

    public static void handle(CrankRodInteractPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                CrankRodInteraction.interact(player, packet.pos(), packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            }
        });
    }
}
