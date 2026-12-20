package com.fish_dan_.data_energistics.common.network.packets.blade;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.render.item.blade.animation.BladeAttackPlayback;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Sent after the accepted swing, including a contact point for targets that die on impact. */
public record BladeHitPayload(UUID attacker, Vec3 contact) implements CustomPacketPayload {

    public static final Type<BladeHitPayload> TYPE = new Type<>(Data_Energistics.id("blade_hit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BladeHitPayload> STREAM_CODEC = CustomPacketPayload.codec(BladeHitPayload::write, BladeHitPayload::new);

    private BladeHitPayload(RegistryFriendlyByteBuf buf) {
        this(buf.readUUID(), buf.readVec3());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUUID(attacker);
        buf.writeVec3(contact);
    }

    @Override
    public Type<BladeHitPayload> type() {
        return TYPE;
    }

    public static void handle(BladeHitPayload payload, IPayloadContext context) {
        Player player = context.player().level().getPlayerByUUID(payload.attacker);
        if (player != null) BladeAttackPlayback.hit(player, payload.contact);
    }
}
