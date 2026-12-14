package com.fish_dan_.data_energistics.common.network.packets.action;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.swordqi.SwordQiEnchantment;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Reports a left click in air, which has no vanilla server-side attack event. */
public final class SwordQiSwingPayload implements CustomPacketPayload {

    public static final SwordQiSwingPayload INSTANCE = new SwordQiSwingPayload();
    public static final Type<SwordQiSwingPayload> TYPE = new Type<>(Data_Energistics.id("sword_qi_swing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SwordQiSwingPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private SwordQiSwingPayload() {}

    @Override
    public Type<SwordQiSwingPayload> type() {
        return TYPE;
    }

    public static void handle(SwordQiSwingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SwordQiEnchantment.onSwingInAir(context.player()));
    }
}
