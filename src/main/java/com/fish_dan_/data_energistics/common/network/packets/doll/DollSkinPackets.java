package com.fish_dan_.data_energistics.common.network.packets.doll;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetTab;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresets;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.doll.skin.SkinEntry;
import com.fish_dan_.data_energistics.common.doll.skin.SkinPng;
import com.fish_dan_.data_energistics.common.doll.skin.SkinRepository;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Optional;
import java.util.UUID;

public final class DollSkinPackets {

    public static final UUID NONE = new UUID(0L, 0L);
    public static final int PAGE_SIZE = 32;

    private DollSkinPackets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, Request::handle);
        registrar.playToServer(BlockFetch.TYPE, BlockFetch.STREAM_CODEC, BlockFetch::handle);
        registrar.playToServer(Upload.TYPE, Upload.STREAM_CODEC, Upload::handle);
        registrar.playToServer(SavePreset.TYPE, SavePreset.STREAM_CODEC, SavePreset::handle);
        registrar.playToServer(RemoveSkin.TYPE, RemoveSkin.STREAM_CODEC, RemoveSkin::handle);
        registrar.playToClient(Catalog.TYPE, Catalog.STREAM_CODEC, Catalog::handle);
        registrar.playToClient(Presets.TYPE, Presets.STREAM_CODEC, Presets::handle);
        registrar.playToClient(Tabs.TYPE, Tabs.STREAM_CODEC, Tabs::handle);
        registrar.playToClient(HiddenSkins.TYPE, HiddenSkins.STREAM_CODEC, HiddenSkins::handle);
        registrar.playToClient(Offer.TYPE, Offer.STREAM_CODEC, Offer::handle);
        registrar.playToClient(Blob.TYPE, Blob.STREAM_CODEC, Blob::handle);
        registrar.playToClient(Result.TYPE, Result.STREAM_CODEC, Result::handle);
    }

    public enum Action {

        SEARCH,
        PREVIEW,
        SHARE,
        FETCH,
        FETCH_ITEM,
        DELETE_TAB;

        private static final Action[] VALUES = values();
        private static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = ByteBufCodecs.VAR_INT
                .map(index -> decodeEnum(VALUES, index), Action::ordinal).cast();
    }

    /**
     * FETCH carries the observed entity ID, and menu operations carry the active container ID. FETCH_ITEM is checked
     * against visible stacks.
     */
    public record Request(Action action, int contextId, UUID id, String query, boolean shared, UUID draftId) implements CustomPacketPayload {

        private static final Type<Request> TYPE = new Type<>(Data_Energistics.id("doll_skin_request"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.composite(
                Action.STREAM_CODEC, Request::action,
                ByteBufCodecs.VAR_INT, Request::contextId,
                UUIDUtil.STREAM_CODEC, Request::id,
                ByteBufCodecs.stringUtf8(48), Request::query,
                ByteBufCodecs.BOOL, Request::shared,
                UUIDUtil.STREAM_CODEC, Request::draftId,
                Request::new);

        public Request(Action action, int contextId, UUID id, String query, boolean shared) {
            this(action, contextId, id, query, shared, NONE);
        }

        private static void handle(Request packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) DollSkinServer.request(player, packet);
            });
        }

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    public record BlockFetch(BlockPos pos, UUID id) implements CustomPacketPayload {

        private static final Type<BlockFetch> TYPE = new Type<>(Data_Energistics.id("doll_block_skin_fetch"));
        private static final StreamCodec<RegistryFriendlyByteBuf, BlockFetch> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, BlockFetch::pos,
                UUIDUtil.STREAM_CODEC, BlockFetch::id,
                BlockFetch::new);

        private static void handle(BlockFetch packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) DollSkinServer.fetchBlock(player, packet.pos(), packet.id());
            });
        }

        @Override
        public Type<BlockFetch> type() {
            return TYPE;
        }
    }

    public record Upload(int menuId, UUID transfer, UUID draftId, boolean shared, boolean slim, int length, int offset, byte[] data)
            implements CustomPacketPayload {

        private static final Type<Upload> TYPE = new Type<>(Data_Energistics.id("doll_skin_upload"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Upload> STREAM_CODEC = StreamCodec.of(
                (buffer, payload) -> {
                    buffer.writeVarInt(payload.menuId());
                    buffer.writeUUID(payload.transfer());
                    buffer.writeUUID(payload.draftId());
                    buffer.writeBoolean(payload.shared());
                    buffer.writeBoolean(payload.slim());
                    buffer.writeVarInt(payload.length());
                    buffer.writeVarInt(payload.offset());
                    ByteBufCodecs.byteArray(SkinPng.CHUNK_BYTES).encode(buffer, payload.data());
                }, buffer -> new Upload(buffer.readVarInt(), buffer.readUUID(), buffer.readUUID(),
                        buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(),
                        ByteBufCodecs.byteArray(SkinPng.CHUNK_BYTES).decode(buffer)));

        private static void handle(Upload packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) DollSkinServer.upload(player, packet);
            });
        }

        @Override
        public Type<Upload> type() {
            return TYPE;
        }
    }

    public enum PresetEdit {

        CREATE,
        BASE,
        ADD_VARIANT,
        VARIANT;

        private static final PresetEdit[] VALUES = values();
        private static final StreamCodec<RegistryFriendlyByteBuf, PresetEdit> STREAM_CODEC = ByteBufCodecs.VAR_INT
                .map(index -> decodeEnum(VALUES, index), PresetEdit::ordinal).cast();
    }

    public record SavePreset(int menuId, UUID draft, PresetEdit edit, UUID tabId, Optional<UUID> previous, DollAppearance appearance)
            implements CustomPacketPayload {

        private static final Type<SavePreset> TYPE = new Type<>(Data_Energistics.id("doll_skin_save_preset"));
        private static final StreamCodec<RegistryFriendlyByteBuf, SavePreset> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SavePreset::menuId,
                UUIDUtil.STREAM_CODEC, SavePreset::draft,
                PresetEdit.STREAM_CODEC, SavePreset::edit,
                UUIDUtil.STREAM_CODEC, SavePreset::tabId,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), SavePreset::previous,
                DollAppearance.STREAM_CODEC, SavePreset::appearance,
                SavePreset::new);

        private static void handle(SavePreset packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) DollSkinServer.savePreset(player, packet);
            });
        }

        @Override
        public Type<SavePreset> type() {
            return TYPE;
        }
    }

    public record Catalog(UUID library, boolean reset, ObjectList<SkinEntry> entries, Optional<UUID> removed) implements CustomPacketPayload {

        private static final Type<Catalog> TYPE = new Type<>(Data_Energistics.id("doll_skin_catalog"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ObjectList<SkinEntry>> ENTRIES = SkinEntry.STREAM_CODEC
                .apply(ByteBufCodecs.list(PAGE_SIZE)).map(ObjectImmutableList::new, entries -> entries);
        private static final StreamCodec<RegistryFriendlyByteBuf, Catalog> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Catalog::library,
                ByteBufCodecs.BOOL, Catalog::reset,
                ENTRIES, Catalog::entries,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Catalog::removed,
                Catalog::new);

        private static void handle(Catalog packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.updateCatalog(packet));
        }

        @Override
        public Type<Catalog> type() {
            return TYPE;
        }
    }

    public record Presets(ObjectList<DollPresets.Group> groups) implements CustomPacketPayload {

        private static final Type<Presets> TYPE = new Type<>(Data_Energistics.id("doll_skin_presets"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Presets> STREAM_CODEC = DollPresets.Group.GROUPS.map(Presets::new, Presets::groups);

        private static void handle(Presets packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.setPresets(packet.groups()));
        }

        @Override
        public Type<Presets> type() {
            return TYPE;
        }
    }

    public record RemoveSkin(int menuId, Optional<UUID> tab, UUID skin) implements CustomPacketPayload {

        private static final Type<RemoveSkin> TYPE = new Type<>(Data_Energistics.id("doll_remove_skin"));
        private static final StreamCodec<RegistryFriendlyByteBuf, RemoveSkin> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RemoveSkin::menuId,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), RemoveSkin::tab,
                UUIDUtil.STREAM_CODEC, RemoveSkin::skin,
                RemoveSkin::new);

        private static void handle(RemoveSkin packet, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) DollSkinServer.removeSkin(player, packet);
            });
        }

        @Override
        public Type<RemoveSkin> type() {
            return TYPE;
        }
    }

    public record HiddenSkins(ObjectList<UUID> ids) implements CustomPacketPayload {

        private static final Type<HiddenSkins> TYPE = new Type<>(Data_Energistics.id("doll_hidden_skins"));
        private static final StreamCodec<RegistryFriendlyByteBuf, HiddenSkins> STREAM_CODEC = UUIDUtil.STREAM_CODEC
                .apply(ByteBufCodecs.list(SkinRepository.MAX_ENTRIES)).map(ids -> new HiddenSkins(new ObjectImmutableList<>(ids)), HiddenSkins::ids).cast();

        private static void handle(HiddenSkins packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.setHiddenSkins(packet.ids()));
        }

        @Override
        public Type<HiddenSkins> type() {
            return TYPE;
        }
    }

    public record Tabs(ObjectList<DollPresetTab> tabs, Optional<UUID> removed) implements CustomPacketPayload {

        private static final Type<Tabs> TYPE = new Type<>(Data_Energistics.id("doll_skin_tabs"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ObjectList<DollPresetTab>> ENTRIES = DollPresetTab.STREAM_CODEC
                .apply(ByteBufCodecs.list(DollPresetTab.MAX_TABS)).map(ObjectImmutableList::new, tabs -> tabs);
        private static final StreamCodec<RegistryFriendlyByteBuf, Tabs> STREAM_CODEC = StreamCodec.composite(
                ENTRIES, Tabs::tabs,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Tabs::removed,
                Tabs::new);

        public Tabs(ObjectList<DollPresetTab> tabs) {
            this(tabs, Optional.empty());
        }

        private static void handle(Tabs packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.updateTabs(packet));
        }

        @Override
        public Type<Tabs> type() {
            return TYPE;
        }
    }

    public record Offer(int entityId, UUID id, String hash) implements CustomPacketPayload {

        private static final Type<Offer> TYPE = new Type<>(Data_Energistics.id("doll_skin_offer"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Offer> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Offer::entityId,
                UUIDUtil.STREAM_CODEC, Offer::id,
                ByteBufCodecs.stringUtf8(64), Offer::hash,
                Offer::new);

        private static void handle(Offer packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.receiveOffer(packet));
        }

        @Override
        public Type<Offer> type() {
            return TYPE;
        }
    }

    public record Blob(UUID library, UUID id, String hash, int length, int offset, byte[] data) implements CustomPacketPayload {

        private static final Type<Blob> TYPE = new Type<>(Data_Energistics.id("doll_skin_blob"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Blob> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Blob::library,
                UUIDUtil.STREAM_CODEC, Blob::id,
                ByteBufCodecs.stringUtf8(64), Blob::hash,
                ByteBufCodecs.VAR_INT, Blob::length,
                ByteBufCodecs.VAR_INT, Blob::offset,
                ByteBufCodecs.byteArray(SkinPng.CHUNK_BYTES), Blob::data,
                Blob::new);

        private static void handle(Blob packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.receiveBlob(packet));
        }

        @Override
        public Type<Blob> type() {
            return TYPE;
        }
    }

    public enum Outcome {

        ERROR,
        FOUND,
        SAVED,
        TAB_SAVED,
        TAB_DELETED,
        PREVIEW_READY,
        SKIN_REMOVED;

        private static final Outcome[] VALUES = values();
        private static final StreamCodec<RegistryFriendlyByteBuf, Outcome> STREAM_CODEC = ByteBufCodecs.VAR_INT
                .map(index -> decodeEnum(VALUES, index), Outcome::ordinal).cast();
    }

    private static <E extends Enum<E>> E decodeEnum(E[] values, int index) {
        if (index < 0 || index >= values.length) throw new DecoderException("Invalid doll skin packet enum value " + index);
        return values[index];
    }

    public record Result(int menuId, Outcome outcome, UUID id, String message, UUID draftId) implements CustomPacketPayload {

        private static final Type<Result> TYPE = new Type<>(Data_Energistics.id("doll_skin_result"));
        private static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Result::menuId,
                Outcome.STREAM_CODEC, Result::outcome,
                UUIDUtil.STREAM_CODEC, Result::id,
                ByteBufCodecs.stringUtf8(64), Result::message,
                UUIDUtil.STREAM_CODEC, Result::draftId,
                Result::new);

        private static void handle(Result packet, IPayloadContext context) {
            context.enqueueWork(() -> ClientDollSkins.receiveResult(packet));
        }

        @Override
        public Type<Result> type() {
            return TYPE;
        }
    }
}
