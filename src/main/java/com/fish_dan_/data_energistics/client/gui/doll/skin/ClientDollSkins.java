package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetTab;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresets;
import com.fish_dan_.data_energistics.common.doll.skin.SkinEntry;
import com.fish_dan_.data_energistics.common.doll.skin.SkinPng;
import com.fish_dan_.data_energistics.common.doll.skin.SkinRepository;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Blob;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.BlockFetch;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Catalog;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Offer;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Result;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayFIFOQueue;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID, value = Dist.CLIENT)
public final class ClientDollSkins {

    private static final Object2ObjectLinkedOpenHashMap<UUID, SkinEntry> CATALOG = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<UUID, DollPresetTab> TABS = new Object2ObjectLinkedOpenHashMap<>();
    private static final ObjectOpenHashSet<UUID> HIDDEN = new ObjectOpenHashSet<>();
    private static final Object2ObjectOpenHashMap<UUID, Wanted> OFFERS = new Object2ObjectOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<String, ResourceLocation> TEXTURES = new Object2ObjectOpenHashMap<>();
    private static final Object2ObjectLinkedOpenHashMap<UUID, Wanted> DOWNLOADS = new Object2ObjectLinkedOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<UUID, Retry> RETRIES = new Object2ObjectOpenHashMap<>();
    private static final Object2ObjectOpenHashMap<UUID, ResourceLocation> PREVIOUS = new Object2ObjectOpenHashMap<>();
    private static final int[] RETRY_SECONDS = { 2, 5, 15 };
    private static final Gson JSON = new Gson();
    private static final ObjectList<DollPresets.Group> BUILTIN_PRESETS = new ObjectImmutableList<>(DollPresetLibrary.getGroups());

    private static UUID library = DollSkinPackets.NONE;
    private static @Nullable ObjectList<SkinEntry> entries;
    @Getter
    private static ObjectList<DollPresets.Group> presets = BUILTIN_PRESETS;
    @Getter
    private static ObjectList<DollPresetTab> tabs = ObjectImmutableList.of();
    private static @Nullable Wanted current;
    private static @Nullable ByteArrayOutputStream receiving;
    private static int length;
    private static long ticks;
    private static long deadline;
    private static long generation;
    @Getter
    private static long revision;
    private static boolean dirty;
    private static CompletableFuture<Void> indexWrite = CompletableFuture.completedFuture(null);
    private static final ObjectArrayFIFOQueue<Result> RESPONSES = new ObjectArrayFIFOQueue<>();

    private ClientDollSkins() {}

    // A login may deliver many catalog pages before either the gallery or the disk writer needs a list.
    public static ObjectList<SkinEntry> getEntries() {
        if (entries == null) entries = new ObjectImmutableList<>(CATALOG.values());
        return entries;
    }

    public static @Nullable DollPresetTab getTab(@Nullable UUID id) {
        return TABS.get(id);
    }

    public static void updateTabs(DollSkinPackets.Tabs update) {
        update.removed().ifPresent(TABS::remove);
        for (var tab : update.tabs()) TABS.put(tab.id(), tab);
        tabs = new ObjectImmutableList<>(TABS.values());
        revision++;
    }

    public static void setHiddenSkins(ObjectList<UUID> ids) {
        HIDDEN.clear();
        HIDDEN.addAll(ids);
        revision++;
    }

    public static boolean isHidden(UUID id) {
        return HIDDEN.contains(id);
    }

    public static @Nullable SkinEntry getEntry(UUID id) {
        return CATALOG.get(id);
    }

    public static @Nullable String getName(UUID id) {
        var entry = getEntry(id);
        return entry == null ? null : entry.name();
    }

    public static @Nullable Result pollResponse() {
        return RESPONSES.isEmpty() ? null : RESPONSES.dequeue();
    }

    public static void receiveResult(Result message) {
        if (message.outcome() == DollSkinPackets.Outcome.PREVIEW_READY && HIDDEN.remove(message.id())) revision++;
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof DollMenu) || player.containerMenu.containerId != message.menuId()) return;
        RESPONSES.enqueue(message);
        revision++;
    }

    public static void setPresets(ObjectList<DollPresets.Group> groups) {
        presets = groups;
        revision++;
    }

    public static void updateCatalog(Catalog packet) {
        if (packet.reset() || !packet.library().equals(library)) {
            clear();
            library = packet.library();
        }

        packet.removed().ifPresent(id -> {
            CATALOG.remove(id);
            PREVIOUS.remove(id);
            cancelDownload(id);
        });
        for (SkinEntry entry : packet.entries()) {
            if (!SkinEntry.validHash(entry.hash())) continue;
            UUID id = entry.id();
            var old = CATALOG.put(id, entry);
            if (old == null || !old.hash().equals(entry.hash())) {
                var texture = old == null ? null : TEXTURES.get(old.hash());
                if (texture != null) PREVIOUS.put(id, texture);
                cancelDownload(id);
                OFFERS.remove(id);
            }
            if (TEXTURES.containsKey(entry.hash())) PREVIOUS.remove(id);
            else enqueue(new Wanted(id, entry.hash(), -1, null, false));
        }
        entries = null;
        dirty = true;
        revision++;
    }

    public static void receiveOffer(Offer packet) {
        if (!SkinEntry.validHash(packet.hash())) return;
        if (CATALOG.containsKey(packet.id())) return;
        Wanted wanted = new Wanted(packet.id(), packet.hash(), packet.entityId(), null, false);
        var old = OFFERS.put(wanted.id(), wanted);
        if (old == null || !old.hash().equals(wanted.hash())) cancelDownload(wanted.id());
        enqueue(wanted);
    }

    public static @Nullable ResourceLocation getTexture(UUID id, int entityId) {
        return getTexture(id, entityId, null, false);
    }

    public static @Nullable ResourceLocation getBlockTexture(UUID id, BlockPos pos) {
        return getTexture(id, -1, pos, false);
    }

    public static @Nullable ResourceLocation getItemTexture(UUID id) {
        return getTexture(id, -1, null, true);
    }

    public static void prioritizePreview(SkinEntry entry) {
        var wanted = new Wanted(entry.id(), entry.hash(), -1, null, false);
        if (canQueue(wanted)) DOWNLOADS.putAndMoveToFirst(wanted.id(), wanted);
    }

    private static @Nullable ResourceLocation getTexture(UUID id, int entityId, @Nullable BlockPos blockPos, boolean item) {
        SkinEntry available = CATALOG.get(id);
        if (available != null) {
            ResourceLocation texture = TEXTURES.get(available.hash());
            if (texture != null) return texture;
            if (!DOWNLOADS.containsKey(id) && canQueue(id)) DOWNLOADS.put(id, new Wanted(id, available.hash(), -1, null, false));
            return PREVIOUS.get(id);
        }
        Wanted wanted = OFFERS.get(id);
        if (wanted != null) {
            ResourceLocation texture = TEXTURES.get(wanted.hash());
            if (texture != null) return texture;
        } else if (entityId >= 0 || blockPos != null || item) {
            wanted = new Wanted(id, "", entityId, blockPos, item);
        }
        if (wanted != null && blockPos != null && !blockPos.equals(wanted.blockPos())) {
            wanted = new Wanted(id, wanted.hash(), -1, blockPos, false);
        } else if (wanted != null && item && !wanted.item()) {
            wanted = new Wanted(id, wanted.hash(), -1, null, true);
        }
        if (wanted != null) enqueue(wanted);
        return null;
    }

    private static void cancelDownload(UUID id) {
        DOWNLOADS.remove(id);
        RETRIES.remove(id);
        if (current != null && current.id().equals(id)) finish();
    }

    private static void enqueue(Wanted wanted) {
        if (canQueue(wanted)) DOWNLOADS.putIfAbsent(wanted.id(), wanted);
    }

    private static boolean canQueue(Wanted wanted) {
        return !TEXTURES.containsKey(wanted.hash()) && canQueue(wanted.id());
    }

    private static boolean canQueue(UUID id) {
        return !library.equals(DollSkinPackets.NONE) && !RETRIES.containsKey(id) && (current == null || !id.equals(current.id()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ticks++;
        if (current != null && ticks >= deadline) failed(current);
        if (!RETRIES.isEmpty() && ticks % 20 == 0) retryDownloads();
        if (current == null && !DOWNLOADS.isEmpty() && Minecraft.getInstance().getConnection() != null) {
            download(DOWNLOADS.removeFirst());
        }
        if (dirty && ticks % 20 == 0) writeIndex();
    }

    private static void writeIndex() {
        dirty = false;
        if (library.equals(DollSkinPackets.NONE)) return;
        UUID root = library;
        var index = new SkinRepository.Index(root, getEntries(), List.of(), Map.of());
        indexWrite = indexWrite.thenRunAsync(() -> {
            try {
                var json = SkinRepository.Index.CODEC.encodeStart(JsonOps.INSTANCE, index).getOrThrow();
                SkinRepository.writeAtomic(path(root).resolve("index.json"), JSON.toJson(json).getBytes(StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException error) {
                Data_Energistics.LOGGER.warn("Unable to cache doll skin index {}", root, error);
            }
        }, Util.ioPool());
    }

    private static void download(Wanted wanted) {
        if (TEXTURES.containsKey(wanted.hash())) {
            PREVIOUS.remove(wanted.id());
            return;
        }
        current = wanted;
        deadline = ticks + 200;
        if (wanted.hash().isEmpty()) {
            request(wanted);
            return;
        }
        UUID root = library;
        long session = generation;
        CompletableFuture.supplyAsync(() -> readCached(root, wanted), Util.ioPool()).thenAccept(image -> Minecraft.getInstance().execute(() -> {
            if (session != generation || current != wanted) {
                if (image != null) image.close();
            } else if (image != null) {
                register(wanted, wanted.hash(), image);
            } else {
                request(wanted);
            }
        }));
    }

    private static @Nullable NativeImage readCached(UUID library, Wanted wanted) {
        Path file = path(library).resolve(wanted.hash() + ".png");
        if (!Files.isRegularFile(file)) return null;
        try (var input = Files.newInputStream(file)) {
            byte[] png = input.readNBytes(SkinPng.MAX_BYTES + 1);
            if (png.length <= SkinPng.MAX_BYTES && SkinPng.hash(png).equals(wanted.hash())) return decodeTexture(png);
        } catch (IOException error) {
            Data_Energistics.LOGGER.debug("Unable to read cached skin {}", wanted.hash(), error);
        }
        return null;
    }

    private static void request(Wanted wanted) {
        if (wanted.blockPos() != null) {
            PacketDistributor.sendToServer(new BlockFetch(wanted.blockPos(), wanted.id()));
        } else {
            var action = wanted.item() ? DollSkinPackets.Action.FETCH_ITEM : DollSkinPackets.Action.FETCH;
            PacketDistributor.sendToServer(new DollSkinPackets.Request(action, wanted.entityId(), wanted.id(), "", false));
        }
    }

    public static void receiveBlob(Blob packet) {
        Wanted wanted = current;
        if (!library.equals(packet.library()) || wanted == null || !wanted.id().equals(packet.id()) || !SkinEntry.validHash(packet.hash()) || (!wanted.hash().isEmpty() && !wanted.hash().equals(packet.hash()))) return;

        if (packet.offset() == 0) {
            if (packet.length() < 1 || packet.length() > SkinPng.MAX_BYTES) return;
            length = packet.length();
            receiving = new ByteArrayOutputStream(length);
        }
        if (receiving == null || packet.length() != length || packet.offset() != receiving.size() || packet.data().length == 0 || packet.data().length > length - packet.offset()) {
            failed(wanted);
            return;
        }
        receiving.writeBytes(packet.data());
        if (receiving.size() != length) return;
        byte[] complete = receiving.toByteArray();
        receiving = null;
        UUID root = library;
        long session = generation;
        String hash = packet.hash();
        CompletableFuture.supplyAsync(() -> acceptTexture(root, hash, complete), Util.ioPool()).thenAccept(image -> Minecraft.getInstance().execute(() -> {
            if (session != generation || current != wanted) {
                if (image != null) image.close();
                return;
            }
            if (image == null) {
                failed(wanted);
            } else {
                register(wanted, hash, image);
            }
        }));
    }

    private static @Nullable NativeImage acceptTexture(UUID library, String hash, byte[] png) {
        if (!SkinPng.hash(png).equals(hash)) return null;
        try {
            NativeImage image = decodeTexture(png);
            try {
                SkinRepository.writeAtomic(path(library).resolve(hash + ".png"), png);
            } catch (IOException error) {
                Data_Energistics.LOGGER.debug("Unable to persist cached skin {}", hash, error);
            }
            return image;
        } catch (IOException error) {
            Data_Energistics.LOGGER.warn("Invalid PNG delivered for doll skin {}", hash, error);
            return null;
        }
    }

    private static NativeImage decodeTexture(byte[] png) throws IOException {
        SkinPng.validateHeader(png);
        return NativeImage.read(png);
    }

    private static Path path(UUID library) {
        return SkinRepository.getRoot().resolve("client").resolve("cache").resolve(library.toString()).resolve("skin");
    }

    private static void register(Wanted wanted, String hash, NativeImage image) {
        ResourceLocation location = Data_Energistics.id("doll_skin/" + hash);
        Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
        TEXTURES.put(hash, location);
        if (!CATALOG.containsKey(wanted.id())) {
            OFFERS.put(wanted.id(), new Wanted(wanted.id(), hash, wanted.entityId(), wanted.blockPos(), wanted.item()));
        }
        PREVIOUS.remove(wanted.id());
        finish();
    }

    private static void failed(Wanted wanted) {
        finish();
        var entry = CATALOG.get(wanted.id());
        int attempt = wanted.attempt();
        if (entry != null && attempt < RETRY_SECONDS.length) {
            var next = new Wanted(entry.id(), entry.hash(), -1, null, false, attempt + 1);
            RETRIES.put(entry.id(), new Retry(ticks + RETRY_SECONDS[attempt] * 20, next));
        } else {
            // World-only offers require a fresh visibility check from the renderer.
            RETRIES.put(wanted.id(), new Retry(ticks + (entry == null ? 100 : 1200), null));
        }
    }

    private static void retryDownloads() {
        var iterator = RETRIES.values().iterator();
        while (iterator.hasNext()) {
            var retry = iterator.next();
            if (ticks < retry.due()) continue;
            iterator.remove();
            if (retry.next() != null) enqueue(retry.next());
        }
    }

    private static void finish() {
        current = null;
        receiving = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (dirty) writeIndex();
        clear();
    }

    private static void clear() {
        generation++;
        var textures = Minecraft.getInstance().getTextureManager();
        for (ResourceLocation texture : TEXTURES.values()) textures.release(texture);
        TEXTURES.clear();
        CATALOG.clear();
        HIDDEN.clear();
        entries = null;
        OFFERS.clear();
        DOWNLOADS.clear();
        RETRIES.clear();
        PREVIOUS.clear();
        presets = BUILTIN_PRESETS;
        TABS.clear();
        tabs = ObjectImmutableList.of();
        RESPONSES.clear();
        current = null;
        receiving = null;
        library = DollSkinPackets.NONE;
        dirty = false;
        revision++;
    }

    private record Retry(long due, @Nullable Wanted next) {}

    private record Wanted(UUID id, String hash, int entityId, @Nullable BlockPos blockPos, boolean item, int attempt) {

        private Wanted(UUID id, String hash, int entityId, @Nullable BlockPos blockPos, boolean item) {
            this(id, hash, entityId, blockPos, item, 0);
        }
    }
}
