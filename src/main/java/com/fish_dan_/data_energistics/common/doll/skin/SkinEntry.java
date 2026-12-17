package com.fish_dan_.data_energistics.common.doll.skin;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public record SkinEntry(UUID id, UUID owner, String name, String hash, boolean shared, boolean slim, Optional<UUID> profile) {

    public static final int MAX_NAME = 48;
    private static final Pattern HASH_PATTERN = Pattern.compile("[a-f0-9]{64}");
    public static final Codec<String> HASH_CODEC = Codec.STRING.validate(hash -> validHash(hash) ? DataResult.success(hash) : DataResult.error(() -> "Invalid SHA-256 skin hash"));
    public static final Codec<SkinEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(SkinEntry::id),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(SkinEntry::owner),
            Codec.STRING.validate(name -> validName(name) ? DataResult.success(name) : DataResult.error(() -> "Invalid skin name"))
                    .fieldOf("name").forGetter(SkinEntry::name),
            HASH_CODEC.fieldOf("hash").forGetter(SkinEntry::hash),
            Codec.BOOL.fieldOf("shared").forGetter(SkinEntry::shared),
            Codec.BOOL.fieldOf("slim").forGetter(SkinEntry::slim),
            UUIDUtil.CODEC.optionalFieldOf("profile").forGetter(SkinEntry::profile))
            .apply(instance, SkinEntry::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkinEntry> STREAM_CODEC = StreamCodec.of(
            (buffer, entry) -> {
                buffer.writeUUID(entry.id());
                buffer.writeUUID(entry.owner());
                buffer.writeUtf(entry.name(), MAX_NAME);
                buffer.writeUtf(entry.hash(), 64);
                buffer.writeBoolean(entry.shared());
                buffer.writeBoolean(entry.slim());
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buffer, entry.profile());
            },
            buffer -> new SkinEntry(buffer.readUUID(), buffer.readUUID(), buffer.readUtf(MAX_NAME), buffer.readUtf(64),
                    buffer.readBoolean(), buffer.readBoolean(), ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buffer)));

    public static boolean validName(String name) {
        return !name.isBlank() && name.length() <= MAX_NAME && name.codePoints().noneMatch(Character::isISOControl);
    }

    public static boolean validHash(String hash) {
        return HASH_PATTERN.matcher(hash).matches();
    }

    public boolean selectableBy(UUID player) {
        return shared || owner.equals(player);
    }

    public SkinEntry withVisibility(boolean visibility) {
        return new SkinEntry(id, owner, name, hash, visibility, slim, profile);
    }
}
