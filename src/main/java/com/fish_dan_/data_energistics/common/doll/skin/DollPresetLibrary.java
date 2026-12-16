package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The bundled variant IDs, arm styles and textures shared by clients and servers. */
public final class DollPresetLibrary {

    private static final ResourceLocation INDEX_PATH = Data_Energistics.id("presets/skin/index.json");
    private static final byte[] INDEX_BYTES = loadIndexBytes();
    private static final Index INDEX = Index.CODEC.parse(JsonOps.INSTANCE,
            JsonParser.parseString(new String(INDEX_BYTES, StandardCharsets.UTF_8))).getOrThrow();

    private DollPresetLibrary() {}

    public static List<DollPresets.Group> getGroups() {
        return INDEX.presets();
    }

    public static List<UUID> getLiveAccounts() {
        return INDEX.liveAccounts();
    }

    public static @Nullable Variant getVariant(UUID id) {
        return INDEX.variants().get(id);
    }

    public static UUID getCurrentId(UUID id) {
        return INDEX.replaced().getOrDefault(id, id);
    }

    public static @Nullable ResourceLocation getTexture(UUID id) {
        var variant = getVariant(id);
        return variant == null ? null : variant.texture();
    }

    public static void install() throws IOException {
        Path directory = SkinRepository.getRoot().resolve("presets").resolve("skin");
        for (var entry : INDEX.variants().entrySet()) {
            writeBundled(directory.resolve(entry.getKey() + ".png"), readAsset(entry.getValue().texture()));
        }
        writeBundled(directory.resolve("index.json"), INDEX_BYTES);
    }

    private static byte[] loadIndexBytes() {
        try {
            return readAsset(INDEX_PATH);
        } catch (IOException error) {
            throw new UncheckedIOException("Could not read the bundled doll skin index", error);
        }
    }

    private static byte[] readAsset(ResourceLocation location) throws IOException {
        String path = "/assets/" + location.getNamespace() + "/" + location.getPath();
        try (var stream = DollPresetLibrary.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing bundled doll skin resource " + location);
            return stream.readAllBytes();
        }
    }

    private static void writeBundled(Path target, byte[] bundled) throws IOException {
        if (Files.notExists(target) || Files.size(target) != bundled.length || !Arrays.equals(Files.readAllBytes(target), bundled)) {
            SkinRepository.writeAtomic(target, bundled);
        }
    }

    public record Variant(ResourceLocation texture, String label, boolean slim) {

        private static final Codec<Variant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Variant::texture),
                Codec.STRING.fieldOf("label").forGetter(Variant::label),
                Codec.BOOL.fieldOf("slim").forGetter(Variant::slim))
                .apply(instance, Variant::new));
    }

    private record Index(List<DollPresets.Group> presets, List<UUID> liveAccounts, Map<UUID, Variant> variants, Map<UUID, UUID> replaced) {

        private static final Codec<Index> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DollPresets.Group.CODEC.listOf(0, DollPresets.MAX_GROUPS).fieldOf("presets").forGetter(Index::presets),
                UUIDUtil.STRING_CODEC.listOf(0, DollPresets.MAX_GROUPS).fieldOf("live_accounts").forGetter(Index::liveAccounts),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Variant.CODEC).fieldOf("variants").forGetter(Index::variants),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC).optionalFieldOf("replaced", Map.of()).forGetter(Index::replaced))
                .apply(instance, Index::new));
    }
}
