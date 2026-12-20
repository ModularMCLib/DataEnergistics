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
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DollPresets(List<Group> presets, Map<ResourceLocation, UUID> legacy) {

    public static final int MAX_GROUPS = 32;
    private static final int MAX_VARIANTS = 32;
    private static final Codec<DollPresets> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Group.CODEC.listOf(0, MAX_GROUPS).optionalFieldOf("presets", List.of()).forGetter(DollPresets::presets),
            Codec.unboundedMap(ResourceLocation.CODEC, UUIDUtil.STRING_CODEC).optionalFieldOf("legacy", Map.of()).forGetter(DollPresets::legacy))
            .apply(instance, DollPresets::new));

    public static DollPresets load(Path file) throws IOException {
        DollPresetLibrary.install();
        if (!Files.exists(file)) {
            SkinRepository.writeAtomic(file, """
                    {
                    "presets": [],
                    "legacy": {}
                    }
                    """.getBytes(StandardCharsets.UTF_8));
        }
        var configured = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow();
        var groups = new Object2ObjectLinkedOpenHashMap<UUID, Group>();
        for (Group group : DollPresetLibrary.getGroups()) groups.put(group.account(), group);
        for (Group group : configured.presets()) groups.merge(group.account(), group, Group::withVariants);
        if (groups.size() > MAX_GROUPS) throw new IOException("Too many doll preset groups: " + groups.size());
        return new DollPresets(new ObjectImmutableList<>(groups.values()), configured.legacy());
    }

    /** Use configured order when multiple accounts share a variant. */
    public static @Nullable Group findBySkin(List<Group> groups, UUID skin) {
        for (Group group : groups) {
            if (group.account().equals(skin) || group.variants().contains(skin)) return group;
        }
        return null;
    }

    public record Group(UUID account, List<UUID> variants) {

        public static final Codec<Group> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("account").forGetter(Group::account),
                UUIDUtil.STRING_CODEC.listOf(0, MAX_VARIANTS).optionalFieldOf("variants", List.of()).forGetter(Group::variants))
                .apply(instance, Group::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Group> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Group::account,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_VARIANTS)), Group::variants,
                Group::new);
        public static final StreamCodec<RegistryFriendlyByteBuf, ObjectList<Group>> GROUPS = STREAM_CODEC
                .apply(ByteBufCodecs.list(MAX_GROUPS)).map(ObjectImmutableList::new, groups -> groups);

        private Group withVariants(Group configured) {
            var ids = new ObjectLinkedOpenHashSet<>(variants);
            ids.addAll(configured.variants());
            if (ids.size() > MAX_VARIANTS) throw new IllegalArgumentException("Too many doll variants for " + account);
            return new Group(account, new ObjectImmutableList<>(ids));
        }
    }
}
