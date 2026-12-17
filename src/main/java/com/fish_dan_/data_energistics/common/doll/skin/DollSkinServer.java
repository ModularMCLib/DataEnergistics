package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Action;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Blob;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Catalog;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.HiddenSkins;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Offer;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Outcome;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.PresetEdit;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Request;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Result;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.SavePreset;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Tabs;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Upload;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.google.common.base.Throwables;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Publishes resource changes on the game thread and serializes file updates on one writer. */
@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class DollSkinServer {

    private static final int PROFILE_REFRESH_TICKS = 5 * 60 * 20;
    private static final int[] PROFILE_RETRY_SECONDS = { 5, 20, 60 };
    private static final Reference2ObjectOpenHashMap<MinecraftServer, DollSkinServer> SERVERS = new Reference2ObjectOpenHashMap<>();

    private final MinecraftServer server;
    private final ExecutorService io = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("DE doll skins").factory());
    private final ExecutorService profiles = Executors.newFixedThreadPool(2, Thread.ofPlatform().daemon().name("DE doll profile ", 1).factory());
    private final CompletableFuture<Loaded> disk;
    private final Object2ObjectLinkedOpenHashMap<UUID, SkinEntry> catalog = new Object2ObjectLinkedOpenHashMap<>();
    private final Object2ObjectOpenHashMap<UUID, PendingUpload> uploads = new Object2ObjectOpenHashMap<>();
    private final Object2ObjectOpenHashMap<UUID, SearchResult> selections = new Object2ObjectOpenHashMap<>();
    private final ObjectOpenHashSet<UUID> busy = new ObjectOpenHashSet<>();
    private final ObjectOpenHashSet<UUID> fetching = new ObjectOpenHashSet<>();
    private final ObjectOpenHashSet<UUID> resolving = new ObjectOpenHashSet<>();
    private final Object2ObjectOpenHashMap<UUID, ProfileRetry> retries = new Object2ObjectOpenHashMap<>();
    private DollPresets presets = new DollPresets(ObjectImmutableList.of(), Map.of());
    private UUID library = DollSkinPackets.NONE;
    private boolean ready;

    private DollSkinServer(MinecraftServer server) {
        this.server = server;
        disk = CompletableFuture.supplyAsync(() -> {
            try {
                var root = SkinRepository.getRoot().resolve("server");
                return new Loaded(SkinRepository.load(root.resolve("resources").resolve("skin")), DollPresets.load(root.resolve("doll_presets.json")));
            } catch (IOException error) {
                throw new CompletionException(error);
            }
        }, io);
        disk.thenAcceptAsync(loaded -> {
            var saved = loaded.repository().getEntries();
            server.execute(() -> initialize(loaded, saved));
        }, io).exceptionally(error -> {
            Data_Energistics.LOGGER.error("Unable to load the doll resource index", error);
            return null;
        });
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        SERVERS.put(event.getServer(), new DollSkinServer(event.getServer()));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        var skins = SERVERS.remove(event.getServer());
        if (skins != null) {
            skins.profiles.shutdownNow();
            skins.io.shutdown();
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var skins = SERVERS.get(player.serverLevel().getServer());
        if (skins != null && skins.ready) skins.sendCatalog(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var skins = SERVERS.get(player.serverLevel().getServer());
            if (skins != null) {
                skins.uploads.remove(player.getUUID());
                skins.selections.remove(player.getUUID());
            }
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        int tick = server.getTickCount();
        if (tick % 20 != 0) return;
        var skins = SERVERS.get(server);
        if (skins == null || !skins.ready) return;
        if (!skins.retries.isEmpty()) skins.retryProfiles(tick);
        if (tick % 100 == 0) skins.uploads.values().removeIf(upload -> upload.expires() < tick);
        if (tick % PROFILE_REFRESH_TICKS == 0 && server.getPlayerCount() > 0) {
            for (var group : skins.presets.presets()) skins.resolvePreset(group.account());
        }
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof DollEntity doll) {
            var skins = SERVERS.get(player.serverLevel().getServer());
            if (skins != null) doll.getAppearance().skin().ifPresent(id -> skins.offer(player, doll, id));
        }
    }

    public static void appearanceChanged(DollEntity doll, UUID id) {
        if (!(doll.level() instanceof ServerLevel level) || !doll.isAddedToLevel() || DollPresetLibrary.getVariant(id) != null) return;
        var skins = SERVERS.get(level.getServer());
        if (skins == null || !skins.ready) return;
        var entry = skins.catalog.get(id);
        if (entry == null) skins.resolvePreset(id);
        else PacketDistributor.sendToPlayersTrackingEntity(doll, new Offer(doll.getId(), id, entry.hash()));
    }

    public static boolean selectable(ServerPlayer player, DollAppearance appearance) {
        if (appearance.skin().isEmpty()) return true;
        UUID id = appearance.skin().orElseThrow();
        if (DollPresetLibrary.getVariant(id) != null) return true;
        var skins = SERVERS.get(player.serverLevel().getServer());
        var entry = skins == null ? null : skins.catalog.get(id);
        return entry != null && entry.selectableBy(player.getUUID());
    }

    public static DollAppearance legacy(ServerLevel level, ResourceLocation legacyId, int variant) {
        var skins = SERVERS.get(level.getServer());
        UUID id = skins == null ? null : skins.presets.legacy().get(legacyId);
        if (id == null) return LegacyDollSkins.appearance(legacyId, variant);
        id = DollPresetLibrary.getCurrentId(id);
        var builtin = DollPresetLibrary.getVariant(id);
        if (builtin != null) return new DollAppearance(Optional.of(id), builtin.slim());
        var entry = skins.catalog.get(id);
        return new DollAppearance(Optional.of(id), entry != null && entry.slim());
    }

    public static @Nullable String getName(ServerLevel level, UUID id) {
        var skins = SERVERS.get(level.getServer());
        var entry = skins == null ? null : skins.catalog.get(id);
        return entry == null ? null : entry.name();
    }

    public static void request(ServerPlayer player, Request request) {
        var skins = SERVERS.get(player.serverLevel().getServer());
        if (skins == null || !skins.ready) {
            if (request.action() != Action.FETCH && request.action() != Action.FETCH_ITEM) {
                reply(player, request.contextId(), Outcome.ERROR, request.id(), "skin_unavailable", request.draftId());
            }
            return;
        }
        if (request.action() == Action.FETCH) {
            skins.fetch(player, request);
            return;
        }
        if (request.action() == Action.FETCH_ITEM) {
            skins.fetchItem(player, request.id());
            return;
        }
        if (!validMenu(player, request.contextId())) return;
        switch (request.action()) {
            case SEARCH -> skins.search(player, request);
            case PREVIEW -> skins.previewSkin(player, request);
            case DELETE_TAB -> skins.deleteTab(player, request);
            case SHARE -> {
                var entry = skins.catalog.get(request.id());
                if (entry != null && entry.owner().equals(player.getUUID()) && entry.profile().isEmpty() && skins.busy.add(player.getUUID())) {
                    skins.onDisk(repository -> repository.share(entry.id(), player.getUUID(), request.shared()),
                            updated -> skins.saved(player, request.contextId(), updated),
                            error -> skins.failure(player, request.contextId(), error));
                }
            }
            case FETCH, FETCH_ITEM -> throw new IllegalStateException("Fetch handled without a menu");
        }
    }

    public static void upload(ServerPlayer player, Upload packet) {
        var skins = SERVERS.get(player.serverLevel().getServer());
        if (skins == null || !skins.ready) {
            if (packet.offset() == 0 && validMenu(player, packet.menuId())) {
                reply(player, packet.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_unavailable", packet.draftId());
            }
            return;
        }
        skins.acceptUpload(player, packet);
    }

    public static void savePreset(ServerPlayer player, SavePreset request) {
        if (!validMenu(player, request.menuId())) return;
        var skins = SERVERS.get(player.serverLevel().getServer());
        if (skins == null || !skins.ready) {
            reply(player, request.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_unavailable", request.draft());
            return;
        }
        DollAppearance appearance = request.appearance();
        boolean validBase = request.edit() != PresetEdit.CREATE || appearance.skin().map(skins.catalog::get)
                .filter(entry -> entry.profile().isPresent() || entry.owner().equals(player.getUUID())).isPresent();
        if (!validBase || (request.edit() != PresetEdit.BASE && appearance.skin().isEmpty()) || (request.edit() == PresetEdit.VARIANT) != request.previous().isPresent() || !selectable(player, appearance)) {
            reply(player, request.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_tab_invalid", request.draft());
            return;
        }
        UUID owner = player.getUUID();
        if (!skins.busy.add(owner)) {
            reply(player, request.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_busy", request.draft());
            return;
        }
        skins.onDisk(repository -> switch (request.edit()) {
            case CREATE -> repository.createTab(owner, appearance);
            case BASE -> repository.editTab(owner, request.tabId(), tab -> tab.withBase(appearance));
            case ADD_VARIANT, VARIANT -> repository.editTab(owner, request.tabId(), tab -> tab.withVariant(appearance, request.previous()));
        }, tab -> {
            skins.busy.remove(owner);
            skins.publishTab(tab);
            if (skins.connected(player)) reply(player, request.menuId(), Outcome.TAB_SAVED, tab.id(), "", request.draft());
        }, error -> {
            skins.busy.remove(owner);
            Data_Energistics.LOGGER.warn("Unable to save doll preset for {}", owner, error);
            if (skins.connected(player)) reply(player, request.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_tab_failed", request.draft());
        });
    }

    public static void removeSkin(ServerPlayer player, DollSkinPackets.RemoveSkin request) {
        int menu = request.menuId();
        if (!validMenu(player, menu)) return;
        var skins = SERVERS.get(player.serverLevel().getServer());
        UUID owner = player.getUUID();
        UUID id = request.skin();
        if (skins == null || !skins.ready) {
            reply(player, menu, Outcome.ERROR, id, "skin_unavailable");
            return;
        }
        if (request.tab().isEmpty() && DollPresets.findBySkin(skins.presets.presets(), id) != null) {
            reply(player, menu, Outcome.ERROR, id, "skin_remove_failed");
            return;
        }
        if (!skins.busy.add(owner)) {
            reply(player, menu, Outcome.ERROR, id, "skin_busy");
            return;
        }
        skins.onDisk(repository -> {
            if (request.tab().isPresent()) {
                var tab = repository.editTab(owner, request.tab().orElseThrow(), current -> current.withoutVariant(id));
                return new Tabs(ObjectImmutableList.of(tab));
            }
            repository.removeFromLibrary(owner, id);
            return new HiddenSkins(repository.getHiddenSkins(owner));
        }, update -> {
            skins.busy.remove(owner);
            var recipient = skins.server.getPlayerList().getPlayer(owner);
            if (recipient != null) PacketDistributor.sendToPlayer(recipient, update);
            if (skins.connected(player)) reply(player, menu, Outcome.SKIN_REMOVED, id, "");
        }, error -> {
            skins.busy.remove(owner);
            Data_Energistics.LOGGER.warn("Unable to remove doll skin {} for {}", id, owner, error);
            if (skins.connected(player)) reply(player, menu, Outcome.ERROR, id, "skin_remove_failed");
        });
    }

    private void deleteTab(ServerPlayer player, Request request) {
        UUID owner = player.getUUID();
        UUID tabId = request.id();
        int menu = request.contextId();
        if (!busy.add(owner)) {
            reply(player, menu, Outcome.ERROR, tabId, "skin_tab_delete_failed");
            return;
        }
        onDisk(repository -> repository.deleteTab(owner, tabId), removed -> {
            busy.remove(owner);
            if (removed) {
                var recipient = server.getPlayerList().getPlayer(owner);
                if (recipient != null) PacketDistributor.sendToPlayer(recipient, new Tabs(ObjectImmutableList.of(), Optional.of(tabId)));
            }
            if (connected(player)) {
                if (removed) reply(player, menu, Outcome.TAB_DELETED, tabId, "");
                else reply(player, menu, Outcome.ERROR, tabId, "skin_tab_delete_failed");
            }
        }, error -> {
            busy.remove(owner);
            Data_Energistics.LOGGER.warn("Unable to delete doll preset {} for {}", tabId, owner, error);
            if (connected(player)) reply(player, menu, Outcome.ERROR, tabId, "skin_tab_delete_failed");
        });
    }

    private void initialize(Loaded loaded, ObjectList<SkinEntry> saved) {
        library = loaded.repository().getLibrary();
        presets = loaded.presets();
        for (SkinEntry entry : saved) catalog.put(entry.id(), entry);
        ready = true;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendCatalog(player);
        for (var group : presets.presets()) {
            resolvePreset(group.account());
            group.variants().forEach(this::resolvePreset);
        }
        presets.legacy().values().forEach(this::resolvePreset);
    }

    private void resolvePreset(UUID id) {
        if (!ready || DollPresetLibrary.getVariant(id) != null || retries.containsKey(id)) return;
        var cached = catalog.get(id);
        if (cached != null && cached.profile().isEmpty()) return;
        resolveProfile(id, 0);
    }

    private void resolveProfile(UUID id, int attempt) {
        if (!resolving.add(id)) return;
        readProfile(id).whenComplete((skin, error) -> server.execute(() -> {
            if (SERVERS.get(server) != this) return;
            if (error != null) {
                profileFailed(id, attempt, "fetch", error);
                return;
            }
            onDisk(repository -> repository.official(skin, null), entry -> {
                resolving.remove(id);
                publish(entry);
            }, cause -> profileFailed(id, attempt, "store", cause));
        }));
    }

    private void profileFailed(UUID id, int attempt, String stage, Throwable error) {
        resolving.remove(id);
        // Only configured profiles warrant background retries. Unknown item IDs need fresh demand.
        boolean retry = attempt < PROFILE_RETRY_SECONDS.length && DollPresets.findBySkin(presets.presets(), id) != null;
        int delay = retry ? PROFILE_RETRY_SECONDS[attempt] : 60;
        retries.put(id, new ProfileRetry(server.getTickCount() + delay * 20, retry ? attempt + 1 : 0));
        if (retry) {
            Data_Energistics.LOGGER.info("Doll profile {} {} failed ({}), retrying in {}s", id, stage, Throwables.getRootCause(error).toString(), delay);
        } else if (attempt > 0) {
            Data_Energistics.LOGGER.warn("Doll profile {} {} failed after {} attempts, cached entry: {}", id, stage, attempt + 1, catalog.containsKey(id), error);
        } else {
            Data_Energistics.LOGGER.debug("Doll profile {} {} failed", id, stage, error);
        }
    }

    private void retryProfiles(int tick) {
        var iterator = retries.object2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var retry = entry.getValue();
            if (tick - retry.due() < 0) continue;
            var id = entry.getKey();
            iterator.remove();
            if (retry.attempt() > 0) resolveProfile(id, retry.attempt());
        }
    }

    private void sendCatalog(ServerPlayer player) {
        var entries = new ObjectArrayList<SkinEntry>();
        for (SkinEntry entry : catalog.values()) {
            if (entry.selectableBy(player.getUUID())) entries.add(entry);
        }
        PacketDistributor.sendToPlayer(player, new Catalog(library, true, ObjectImmutableList.of(), Optional.empty()));
        PacketDistributor.sendToPlayer(player, new DollSkinPackets.Presets(new ObjectImmutableList<>(presets.presets())));
        for (int start = 0; start < entries.size(); start += DollSkinPackets.PAGE_SIZE) {
            var page = new ObjectImmutableList<>(entries.subList(start, Math.min(start + DollSkinPackets.PAGE_SIZE, entries.size())));
            PacketDistributor.sendToPlayer(player, new Catalog(library, false, page, Optional.empty()));
        }
        onDisk(repository -> repository.getTabs(player.getUUID()), tabs -> {
            if (connected(player) && !tabs.isEmpty()) PacketDistributor.sendToPlayer(player, new Tabs(tabs));
        }, error -> Data_Energistics.LOGGER.warn("Unable to read doll presets for {}", player.getUUID(), error));
        onDisk(repository -> repository.getHiddenSkins(player.getUUID()), hidden -> {
            if (connected(player) && !hidden.isEmpty()) PacketDistributor.sendToPlayer(player, new HiddenSkins(hidden));
        }, error -> Data_Energistics.LOGGER.warn("Unable to read hidden doll skins for {}", player.getUUID(), error));
    }

    private void publish(SkinEntry entry) {
        retries.remove(entry.id());
        var old = catalog.put(entry.id(), entry);
        if (entry.equals(old)) return;
        Catalog add = new Catalog(library, false, ObjectImmutableList.of(entry), Optional.empty());
        Catalog remove = new Catalog(library, false, ObjectImmutableList.of(), Optional.of(entry.id()));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID viewer = player.getUUID();
            if (entry.selectableBy(viewer)) PacketDistributor.sendToPlayer(player, add);
            else if (old != null && old.selectableBy(viewer)) PacketDistributor.sendToPlayer(player, remove);
        }
    }

    private void publishTab(DollPresetTab tab) {
        var player = server.getPlayerList().getPlayer(tab.owner());
        if (player != null) PacketDistributor.sendToPlayer(player, new Tabs(ObjectImmutableList.of(tab)));
    }

    private void offer(ServerPlayer player, DollEntity doll, UUID id) {
        if (DollPresetLibrary.getVariant(id) != null) return;
        var entry = catalog.get(id);
        if (entry == null) {
            resolvePreset(id);
        } else {
            PacketDistributor.sendToPlayer(player, new Offer(doll.getId(), id, entry.hash()));
        }
    }

    public static void fetchBlock(ServerPlayer player, BlockPos pos, UUID id) {
        var level = player.serverLevel();
        var skins = SERVERS.get(level.getServer());
        if (skins == null || !skins.ready || !level.isInWorldBounds(pos)) return;
        ChunkPos chunkPos = new ChunkPos(pos);
        if (!level.getChunkSource().chunkMap.getPlayers(chunkPos, false).contains(player)) return;
        var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
        if (chunk != null && chunk.getBlockEntity(pos) instanceof DollBlockEntity doll && doll.getBlockState().is(DEBlocks.DOLL.get()) && doll.getAppearance().skin().filter(id::equals).isPresent()) {
            skins.fetch(player, id);
        }
    }

    private void fetch(ServerPlayer player, Request request) {
        SkinEntry entry = catalog.get(request.id());
        if ((entry != null && entry.selectableBy(player.getUUID())) || observes(player, request)) {
            fetch(player, request.id());
        }
    }

    private void fetchItem(ServerPlayer player, UUID id) {
        if (fetching.contains(player.getUUID())) return;
        var entry = catalog.get(id);
        if ((entry != null && entry.selectableBy(player.getUUID())) || seesDollItem(player, id)) fetch(player, id);
    }

    private void fetch(ServerPlayer player, UUID id) {
        SkinEntry entry = catalog.get(id);
        if (entry == null) {
            resolvePreset(id);
            return;
        }
        if (!fetching.add(player.getUUID())) return;
        onDisk(repository -> repository.read(entry), bytes -> {
            fetching.remove(player.getUUID());
            if (!connected(player)) return;
            for (int offset = 0; offset < bytes.length; offset += SkinPng.CHUNK_BYTES) {
                PacketDistributor.sendToPlayer(player, new Blob(library, entry.id(), entry.hash(), bytes.length, offset,
                        Arrays.copyOfRange(bytes, offset, Math.min(offset + SkinPng.CHUNK_BYTES, bytes.length))));
            }
        }, error -> {
            fetching.remove(player.getUUID());
            if (entry.profile().isPresent()) {
                if (entry.equals(catalog.get(id))) resolvePreset(id);
                Data_Energistics.LOGGER.debug("Unable to read cached account skin {}", id, error);
            } else {
                Data_Energistics.LOGGER.warn("Unable to read uploaded doll skin {}", id, error);
            }
        });
    }

    private static boolean observes(ServerPlayer player, Request request) {
        var level = player.serverLevel();
        return level.getEntity(request.contextId()) instanceof DollEntity doll && doll.getAppearance().skin().filter(request.id()::equals).isPresent() && level.getChunkSource().chunkMap.getPlayers(new ChunkPos(doll.blockPosition()), false).contains(player);
    }

    private static boolean seesDollItem(ServerPlayer player, UUID id) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (dollItemUsesSkin(inventory.getItem(slot), id)) return true;
        }
        var level = player.serverLevel();
        for (ServerPlayer holder : level.players()) {
            if (holder == player || holder.isInvisibleTo(player) || !holder.broadcastToPlayer(player)) continue;
            if ((dollItemUsesSkin(holder.getMainHandItem(), id) || dollItemUsesSkin(holder.getOffhandItem(), id)) && level.getChunkSource().chunkMap.getPlayers(holder.chunkPosition(), false).contains(player)) return true;
        }
        return false;
    }

    private static boolean dollItemUsesSkin(ItemStack stack, UUID id) {
        if (!stack.is(DEItems.DOLL.get())) return false;
        var contents = stack.get(DEDataComponents.DOLL_CONTENTS.get());
        return contents != null && contents.appearance().skin().filter(id::equals).isPresent();
    }

    private void search(ServerPlayer player, Request request) {
        if (!busy.add(player.getUUID())) {
            reply(player, request.contextId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_busy", request.draftId());
            return;
        }
        selections.remove(player.getUUID());
        CompletableFuture.supplyAsync(() -> {
            try {
                return MinecraftSkinProfiles.find(request.query());
            } catch (Exception error) {
                throw new CompletionException(error);
            }
        }, Util.ioPool()).whenComplete((profile, error) -> server.execute(() -> {
            busy.remove(player.getUUID());
            if (!validMenu(player, request.contextId()) || !connected(player)) return;
            if (error != null) {
                reply(player, request.contextId(), Outcome.ERROR, DollSkinPackets.NONE, "profile_missing", request.draftId());
                return;
            }
            selections.put(player.getUUID(), new SearchResult(request.contextId(), request.draftId(), profile));
            reply(player, request.contextId(), Outcome.FOUND, profile.getId(), profile.getName(), request.draftId());
        }));
    }

    private void previewSkin(ServerPlayer player, Request request) {
        var selected = selections.get(player.getUUID());
        if (selected == null || selected.menuId() != request.contextId() || !selected.draft().equals(request.draftId()) || !selected.profile().getId().equals(request.id()) || !busy.add(player.getUUID())) {
            reply(player, request.contextId(), Outcome.ERROR, request.id(), "skin_profile_failed", request.draftId());
            return;
        }
        readProfile(request.id()).whenComplete((skin, error) -> server.execute(() -> {
            if (error != null) {
                busy.remove(player.getUUID());
                Data_Energistics.LOGGER.debug("Unable to fetch Minecraft skin {}", request.id(), error);
                if (connected(player)) reply(player, request.contextId(), Outcome.ERROR, request.id(), "skin_profile_failed", request.draftId());
                return;
            }
            onDisk(repository -> repository.official(skin, player.getUUID()), entry -> {
                selections.remove(player.getUUID(), selected);
                readyPreview(player, request.contextId(), request.draftId(), entry);
            }, cause -> failure(player, request.contextId(), request.draftId(), cause));
        }));
    }

    private CompletableFuture<MinecraftSkinProfiles.ProfileSkin> readProfile(UUID id) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return MinecraftSkinProfiles.texture(id);
            } catch (Exception error) {
                throw new CompletionException(error);
            }
        }, profiles);
    }

    private void acceptUpload(ServerPlayer player, Upload packet) {
        UUID owner = player.getUUID();
        if (packet.offset() == 0) {
            if (!validMenu(player, packet.menuId())) return;
            if (busy.contains(owner) || packet.length() < 1 || packet.length() > SkinPng.MAX_BYTES) {
                reply(player, packet.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_upload_failed", packet.draftId());
                return;
            }
            uploads.put(owner, new PendingUpload(packet.transfer(), packet.draftId(), packet.menuId(), packet.shared(), packet.slim(),
                    packet.length(), server.getTickCount() + 200, new ByteArrayOutputStream(packet.length())));
        }

        var pending = uploads.get(owner);
        if (pending == null) return;
        if (!pending.id().equals(packet.transfer()) || !pending.draftId().equals(packet.draftId()) || pending.menuId() != packet.menuId() || server.getTickCount() > pending.expires() || pending.bytes().size() != packet.offset() || packet.data().length == 0 || packet.data().length > pending.length() - packet.offset()) {
            uploads.remove(owner);
            reply(player, pending.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_upload_failed", pending.draftId());
            return;
        }
        pending.bytes().writeBytes(packet.data());
        if (pending.bytes().size() != pending.length()) return;
        uploads.remove(owner);
        if (!validMenu(player, pending.menuId())) return;
        if (!busy.add(owner)) {
            reply(player, pending.menuId(), Outcome.ERROR, DollSkinPackets.NONE, "skin_busy", pending.draftId());
            return;
        }
        byte[] received = pending.bytes().toByteArray();
        String name = player.getGameProfile().getName();
        onDisk(repository -> repository.add(owner, name, SkinPng.decode(received), pending.shared(), pending.slim()),
                entry -> readyPreview(player, pending.menuId(), pending.draftId(), entry),
                error -> failure(player, pending.menuId(), pending.draftId(), error));
    }

    private void readyPreview(ServerPlayer player, int menu, UUID draft, SkinEntry entry) {
        busy.remove(player.getUUID());
        publish(entry);
        if (connected(player)) reply(player, menu, Outcome.PREVIEW_READY, entry.id(), entry.name(), draft);
    }

    private void saved(ServerPlayer player, int menu, SkinEntry entry) {
        busy.remove(player.getUUID());
        publish(entry);
        if (connected(player)) reply(player, menu, Outcome.SAVED, entry.id(), "");
    }

    private void failure(ServerPlayer player, int menu, Throwable error) {
        failure(player, menu, DollSkinPackets.NONE, error);
    }

    private void failure(ServerPlayer player, int menu, UUID draft, Throwable error) {
        busy.remove(player.getUUID());
        Data_Energistics.LOGGER.warn("Unable to import doll skin for {}", player.getUUID(), error);
        if (connected(player)) reply(player, menu, Outcome.ERROR, DollSkinPackets.NONE, "skin_upload_failed", draft);
    }

    private boolean connected(ServerPlayer player) {
        return server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    private static boolean validMenu(ServerPlayer player, int id) {
        return player.containerMenu instanceof DollMenu menu && menu.containerId == id && menu.stillValid(player);
    }

    private static void reply(ServerPlayer player, int menu, Outcome result, UUID id, String message) {
        reply(player, menu, result, id, message, DollSkinPackets.NONE);
    }

    private static void reply(ServerPlayer player, int menu, Outcome result, UUID id, String message, UUID draft) {
        PacketDistributor.sendToPlayer(player, new Result(menu, result, id, message, draft));
    }

    private <T> void onDisk(DiskAction<T> action, Consumer<T> success, Consumer<Throwable> failure) {
        disk.thenApplyAsync(loaded -> {
            try {
                return action.run(loaded.repository());
            } catch (IOException error) {
                throw new CompletionException(error);
            }
        }, io).whenComplete((result, error) -> server.execute(() -> {
            if (error == null) success.accept(result);
            else failure.accept(error);
        }));
    }

    @FunctionalInterface
    private interface DiskAction<T> {

        /** Runs against the single writer, with file failures surfaced to the requesting session. */
        T run(SkinRepository repository) throws IOException;
    }

    private record Loaded(SkinRepository repository, DollPresets presets) {}

    private record ProfileRetry(int due, int attempt) {}

    private record SearchResult(int menuId, UUID draft, GameProfile profile) {}

    private record PendingUpload(UUID id, UUID draftId, int menuId, boolean shared, boolean slim, int length, int expires, ByteArrayOutputStream bytes) {}
}
