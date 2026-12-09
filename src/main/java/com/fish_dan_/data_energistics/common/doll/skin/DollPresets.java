package com.fish_dan_.data_energistics.common.doll.skin;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DollPresets(List<Group> presets, Map<ResourceLocation, UUID> legacy) {

    private static final Codec<DollPresets> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Group.CODEC.listOf(0, 32).optionalFieldOf("presets", List.of()).forGetter(DollPresets::presets),
            Codec.unboundedMap(ResourceLocation.CODEC, UUIDUtil.STRING_CODEC).optionalFieldOf("legacy", Map.of()).forGetter(DollPresets::legacy))
            .apply(instance, DollPresets::new));

    public static DollPresets load(Path file) throws IOException {
        if (!Files.exists(file)) {
            SkinRepository.writeAtomic(file, """
                    {
                    "presets": [],
                    "legacy": {}
                    }
                    """.getBytes(StandardCharsets.UTF_8));
        }
        return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow();
    }

    public record Group(UUID account, List<UUID> variants) {

        private static final Codec<Group> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("account").forGetter(Group::account),
                UUIDUtil.STRING_CODEC.listOf(0, 32).optionalFieldOf("variants", List.of()).forGetter(Group::variants))
                .apply(instance, Group::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Group> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Group::account,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(32)), Group::variants,
                Group::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, ObjectList<Group>> GROUPS = STREAM_CODEC
                .apply(ByteBufCodecs.list(32)).map(ObjectImmutableList::new, groups -> groups);
    }
}
