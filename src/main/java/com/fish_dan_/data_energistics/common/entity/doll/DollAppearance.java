package com.fish_dan_.data_energistics.common.entity.doll;

import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.UUID;

/** Only a skin reference and the chosen arm geometry belong to a doll's stored appearance. */
public record DollAppearance(Optional<UUID> skin, boolean slim) {

    public static final DollAppearance DEFAULT = new DollAppearance(Optional.empty(), false);
    public static final Codec<DollAppearance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("skin").forGetter(DollAppearance::skin),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(DollAppearance::slim))
            .apply(instance, (skin, slim) -> new DollAppearance(skin.map(DollPresetLibrary::currentId), slim)));
    public static final StreamCodec<RegistryFriendlyByteBuf, DollAppearance> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), DollAppearance::skin,
            ByteBufCodecs.BOOL, DollAppearance::slim,
            DollAppearance::new);
}
