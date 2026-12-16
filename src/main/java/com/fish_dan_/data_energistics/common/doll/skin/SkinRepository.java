package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;

import net.minecraft.core.UUIDUtil;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** The server's resource index and immutable PNG blobs. Access on the library's I/O executor. */
public final class SkinRepository {

    private static final Gson JSON = new Gson();
    public static final int MAX_ENTRIES = 4096;
    private static final int MAX_PER_PLAYER = 64;

    public static Path root() {
        return Data_Energistics.getGameDir().resolve("data_energistics");
    }

    private final UUID library;
    private final Path directory;
    private final Object2ObjectLinkedOpenHashMap<UUID, SkinEntry> skins = new Object2ObjectLinkedOpenHashMap<>();
    private final Object2ObjectOpenHashMap<UUID, List<UUID>> hiddenByOwner = new Object2ObjectOpenHashMap<>();
    private final Object2ObjectLinkedOpenHashMap<UUID, Object2ObjectLinkedOpenHashMap<UUID, DollPresetTab>> tabsByOwner = new Object2ObjectLinkedOpenHashMap<>();

    private SkinRepository(Path directory, Index index) {
        this.directory = directory;
        library = index.library();
        hiddenByOwner.putAll(index.hiddenSkins());
        for (SkinEntry entry : index.skin()) {
            if (skins.putIfAbsent(entry.id(), entry) != null) throw new IllegalArgumentException("Duplicate skin ID " + entry.id());
        }
        for (DollPresetTab tab : index.presetTabs()) {
            var tabs = tabsByOwner.computeIfAbsent(tab.owner(), owner -> new Object2ObjectLinkedOpenHashMap<>());
            if (tabs.size() >= DollPresetTab.MAX_TABS || tabs.putIfAbsent(tab.id(), tab) != null) {
                throw new IllegalArgumentException("Invalid doll preset tab " + tab.id());
            }
        }
    }

    static SkinRepository load(Path directory) throws IOException {
        Path path = directory.resolve("index.json");
        if (Files.exists(path)) {
            return new SkinRepository(directory, Index.CODEC.parse(JsonOps.INSTANCE,
                    JsonParser.parseString(Files.readString(path))).getOrThrow());
        }
        SkinRepository repository = new SkinRepository(directory, new Index(UUID.randomUUID(), List.of()));
        repository.save();
        return repository;
    }

    UUID library() {
        return library;
    }

    ObjectList<SkinEntry> snapshot() {
        return new ObjectImmutableList<>(skins.values());
    }

    ObjectList<DollPresetTab> tabs(UUID owner) {
        var tabs = tabsByOwner.get(owner);
        return tabs == null ? ObjectImmutableList.of() : new ObjectImmutableList<>(tabs.values());
    }

    ObjectList<UUID> hiddenSkins(UUID owner) {
        return new ObjectImmutableList<>(hiddenByOwner.getOrDefault(owner, List.of()));
    }

    // Library membership is personal. Other players, presets and placed dolls still reference the same PNG.
    void removeFromLibrary(UUID owner, UUID skin) throws IOException {
        var entry = skins.get(skin);
        if (entry == null || !entry.selectableBy(owner)) throw new IOException("Skin unavailable: " + skin);
        var previous = hiddenByOwner.getOrDefault(owner, List.of());
        if (previous.contains(skin)) return;
        var updated = new ObjectArrayList<>(previous);
        updated.add(skin);
        hiddenByOwner.put(owner, updated);
        try {
            save();
        } catch (IOException | RuntimeException error) {
            if (previous.isEmpty()) hiddenByOwner.remove(owner);
            else hiddenByOwner.put(owner, previous);
            throw error;
        }
    }

    DollPresetTab createTab(UUID owner, DollAppearance base) throws IOException {
        var tabs = tabsByOwner.computeIfAbsent(owner, id -> new Object2ObjectLinkedOpenHashMap<>());
        if (tabs.size() >= DollPresetTab.MAX_TABS) throw new IOException("Doll preset tab capacity reached");
        var tab = new DollPresetTab(UUID.randomUUID(), owner, "", base, ObjectImmutableList.of());
        tabs.put(tab.id(), tab);
        try {
            save();
            return tab;
        } catch (IOException | RuntimeException error) {
            tabs.remove(tab.id());
            throw error;
        }
    }

    boolean deleteTab(UUID owner, UUID tabId) throws IOException {
        var tabs = tabsByOwner.get(owner);
        if (tabs == null || !tabs.containsKey(tabId)) return false;
        var remaining = tabs.clone();
        remaining.remove(tabId);
        tabsByOwner.put(owner, remaining);
        try {
            save();
        } catch (IOException | RuntimeException error) {
            tabsByOwner.put(owner, tabs);
            throw error;
        }
        if (remaining.isEmpty()) tabsByOwner.remove(owner);
        return true;
    }

    DollPresetTab editTab(UUID owner, UUID tabId, UnaryOperator<DollPresetTab> edit) throws IOException {
        var tabs = tabsByOwner.get(owner);
        var tab = tabs == null ? null : tabs.get(tabId);
        if (tab == null) throw new IOException("Doll preset tab unavailable: " + tabId);
        var updated = edit.apply(tab);
        if (updated.equals(tab)) return tab;
        tabs.put(tabId, updated);
        try {
            save();
            return updated;
        } catch (IOException | RuntimeException error) {
            tabs.put(tabId, tab);
            throw error;
        }
    }

    SkinEntry add(UUID owner, String name, SkinPng png, boolean shared, boolean slim) throws IOException {
        int owned = 0;
        for (SkinEntry entry : skins.values()) {
            if (!entry.owner().equals(owner) || entry.profile().isPresent()) continue;
            if (entry.hash().equals(png.hash()) && entry.slim() == slim) {
                storeTexture(png);
                return put(new SkinEntry(entry.id(), owner, name, png.hash(), shared, slim, Optional.empty()), owner);
            }
            owned++;
        }
        if (skins.size() >= MAX_ENTRIES || owned >= MAX_PER_PLAYER) throw new IOException("Skin library capacity reached");
        storeTexture(png);
        return put(new SkinEntry(UUID.randomUUID(), owner, name, png.hash(), shared, slim, Optional.empty()), owner);
    }

    SkinEntry official(MinecraftSkinProfiles.ProfileSkin imported, @Nullable UUID importer) throws IOException {
        UUID id = imported.profile().getId();
        SkinPng png = imported.png();
        storeTexture(png);
        return put(new SkinEntry(id, id, imported.profile().getName(), png.hash(), true, imported.slim(), Optional.of(id)), importer);
    }

    SkinEntry share(UUID id, UUID owner, boolean shared) throws IOException {
        SkinEntry entry = skins.get(id);
        if (entry == null || !entry.owner().equals(owner)) throw new IOException("Skin sharing permission changed");
        return put(entry.withVisibility(shared), null);
    }

    byte[] read(SkinEntry entry) throws IOException {
        try (var input = Files.newInputStream(texture(entry.hash()))) {
            byte[] bytes = input.readNBytes(SkinPng.MAX_BYTES + 1);
            if (bytes.length > SkinPng.MAX_BYTES || !entry.hash().equals(SkinPng.hash(bytes))) {
                throw new IOException("Invalid cached skin content for " + entry.id());
            }
            return bytes;
        }
    }

    private Path texture(String hash) {
        return directory.resolve("skin").resolve(hash + ".png");
    }

    private void storeTexture(SkinPng png) throws IOException {
        Path target = texture(png.hash());
        if (Files.isRegularFile(target)) {
            try (var input = Files.newInputStream(target)) {
                if (Arrays.equals(input.readNBytes(png.bytes().length + 1), png.bytes())) return;
            }
        }
        writeAtomic(target, png.bytes());
    }

    private SkinEntry put(SkinEntry entry, @Nullable UUID importer) throws IOException {
        var previous = skins.put(entry.id(), entry);
        var hidden = importer == null ? null : hiddenByOwner.get(importer);
        boolean restore = hidden != null && hidden.contains(entry.id());
        if (entry.equals(previous) && !restore) return entry;
        if (restore) {
            var updated = new ObjectArrayList<>(hidden);
            updated.remove(entry.id());
            if (updated.isEmpty()) hiddenByOwner.remove(importer);
            else hiddenByOwner.put(importer, updated);
        }
        try {
            save();
            return entry;
        } catch (IOException | RuntimeException error) {
            if (previous == null) skins.remove(entry.id());
            else skins.put(entry.id(), previous);
            if (restore) hiddenByOwner.put(importer, hidden);
            throw error;
        }
    }

    private void save() throws IOException {
        var tabs = new ObjectArrayList<DollPresetTab>();
        for (var ownerTabs : tabsByOwner.values()) tabs.addAll(ownerTabs.values());
        var payload = Index.CODEC.encodeStart(JsonOps.INSTANCE, new Index(library, snapshot(), tabs, hiddenByOwner)).getOrThrow();
        writeAtomic(directory.resolve("index.json"), JSON.toJson(payload).getBytes(StandardCharsets.UTF_8));
    }

    public static void writeAtomic(Path target, byte[] bytes) throws IOException {
        Path directory = target.getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".pending-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public record Index(UUID library, List<SkinEntry> skin, List<DollPresetTab> presetTabs, Map<UUID, List<UUID>> hiddenSkins) {

        public static final Codec<Index> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("library").forGetter(Index::library),
                SkinEntry.CODEC.listOf().fieldOf("skin").forGetter(Index::skin),
                DollPresetTab.CODEC.listOf().optionalFieldOf("preset_tabs", List.of()).forGetter(Index::presetTabs),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC.listOf(0, MAX_ENTRIES))
                        .optionalFieldOf("hidden_skins", Map.of()).forGetter(Index::hiddenSkins))
                .apply(instance, Index::new));

        public Index(UUID library, List<SkinEntry> skin, List<DollPresetTab> presetTabs) {
            this(library, skin, presetTabs, Map.of());
        }

        public Index(UUID library, List<SkinEntry> skin) {
            this(library, skin, List.of());
        }
    }
}
