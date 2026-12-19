package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.client.render.overlay.PlatformOreRenderer;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.data.DEAttachments;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.effect.reboot.RadixReboot;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.DomainStasis;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.StasisDomainSavedData;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunLockAction;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.OreSurveyDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.ProspectingFilters;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.ShieldVisualSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.WeaponPlatformTicker;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.SuppressedEffects;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformMenu;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketHandler;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import com.lowdragmc.lowdraglib2.utils.ByteBufUtil;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** LDLib2 RPC boundary. Settings are accepted only for the equipped platform's complete menu. */
public final class PlatformRpc {

    public static final String REQUEST = "data_energistics:weapon_platform_request";
    public static final String SNAPSHOT = "data_energistics:weapon_platform_snapshot";
    public static final String RADAR = "data_energistics:weapon_platform_radar";
    public static final String ORES = "data_energistics:weapon_platform_ores";
    public static final String ORE_FILTER = "data_energistics:weapon_platform_ore_filter";
    public static final String SHIELD_VISUAL = "data_energistics:weapon_platform_shield_visual";
    public static final String LOCK = "data_energistics:weapon_platform_lock";
    public static final String INPUT = "data_energistics:weapon_platform_input";
    public static final String TARGETS = "data_energistics:weapon_platform_targets";
    public static final String EFFECT_SUPPRESSION = "data_energistics:weapon_platform_effect_suppression";
    public static final String EFFECT_CATEGORY = "data_energistics:weapon_platform_effect_category";

    private PlatformRpc() {}

    @RequiredArgsConstructor
    public enum Action {

        OPEN(false),
        RALLY(false),
        DOMAIN(false),
        REBOOT(true),
        PROTECTION(true),
        ATTACK(true),
        HUD(true);

        private final boolean menuRequired;

        public void send(Player player) {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(REQUEST, this);
        }
    }

    public static void register() {
        DomainRpc.register();
        RPCPacketDistributor.registerPacket(SHIELD_VISUAL, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> ShieldVisualSnapshot.STREAM_CODEC.encode(buffer, (ShieldVisualSnapshot) args[0]), Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] bytes) {
                Object[] args = new Object[1];
                ByteBufUtil.readCustomData(bytes, buffer -> args[0] = ShieldVisualSnapshot.STREAM_CODEC.decode(buffer), Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                if (sender.isServer()) {
                    var snapshot = (ShieldVisualSnapshot) args[0];
                    PlatformClientState.shields.put(snapshot.entity(), snapshot);
                }
            }
        });
        RPCPacketDistributor.registerPacket(ORES, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> OreSurveyDelta.STREAM_CODEC.encode(buffer, (OreSurveyDelta) args[0]), Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] data) {
                Object[] args = new Object[1];
                ByteBufUtil.readCustomData(data, buffer -> args[0] = OreSurveyDelta.STREAM_CODEC.decode(buffer), Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                if (sender.isServer()) PlatformOreRenderer.accept((OreSurveyDelta) args[0]);
            }
        });
        RPCPacketDistributor.registerPacket(RADAR, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> RadarDelta.STREAM_CODEC.encode(buffer, (RadarDelta) args[0]), Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] data) {
                Object[] args = new Object[1];
                ByteBufUtil.readCustomData(data, buffer -> args[0] = RadarDelta.STREAM_CODEC.decode(buffer), Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                if (sender.isServer()) PlatformClientState.radar((RadarDelta) args[0]);
            }
        });
        RPCPacketDistributor.registerPacket(SNAPSHOT, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> PlatformSnapshot.STREAM_CODEC.encode(buffer, (PlatformSnapshot) args[0]), Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] data) {
                Object[] args = new Object[1];
                ByteBufUtil.readCustomData(data, buffer -> args[0] = PlatformSnapshot.STREAM_CODEC.decode(buffer), Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                if (sender.isServer()) PlatformClientState.accept((PlatformSnapshot) args[0]);
            }
        });
        RPCPacketDistributor.registerPacket(EFFECT_SUPPRESSION, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> ResourceLocation.STREAM_CODEC.encode(buffer, (ResourceLocation) args[0]), Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] data) {
                Object[] args = new Object[1];
                ByteBufUtil.readCustomData(data, buffer -> args[0] = ResourceLocation.STREAM_CODEC.decode(buffer), Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                ServerPlayer player = sender.asPlayer();
                if (player == null || !WeaponPlatformMenu.isOpen(player) || DomainStasis.frozen(player)) return;
                PlatformRuntime runtime = WeaponPlatformTicker.runtime(player);
                if (runtime == null || !ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(PlatformChipUpgrades.EFFECT_SUPPRESSION)) return;
                ResourceLocation id = (ResourceLocation) args[0];
                if (!BuiltInRegistries.MOB_EFFECT.containsKey(id)) return;
                var settings = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, SuppressedEffects.DEFAULT).toggle(id);
                runtime.platform.set(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, settings);
                push(player, PlatformSnapshot.capture(runtime));
            }
        });
        RPCPacketDistributor.registerPacket(EFFECT_CATEGORY, new RPCPacketHandler() {

            @Override
            public byte[] args2Bytes(Object... args) {
                return ByteBufUtil.writeCustomData(buffer -> {
                    buffer.writeVarInt((int) args[0]);
                    buffer.writeBoolean((boolean) args[1]);
                }, Platform.getFrozenRegistry());
            }

            @Override
            public Object[] bytes2Args(byte[] data) {
                Object[] args = new Object[2];
                ByteBufUtil.readCustomData(data, buffer -> {
                    args[0] = buffer.readVarInt();
                    args[1] = buffer.readBoolean();
                }, Platform.getFrozenRegistry());
                return args;
            }

            @Override
            public void handler(RPCSender sender, Object... args) {
                ServerPlayer player = sender.asPlayer();
                int categoryIndex = (int) args[0];
                if (player == null || !WeaponPlatformMenu.isOpen(player) || DomainStasis.frozen(player) || categoryIndex < 0 || categoryIndex >= MobEffectCategory.values().length) return;
                PlatformRuntime runtime = WeaponPlatformTicker.runtime(player);
                if (runtime == null || !ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(PlatformChipUpgrades.EFFECT_SUPPRESSION)) return;
                MobEffectCategory category = MobEffectCategory.values()[categoryIndex];
                boolean suppressed = (boolean) args[1];
                var effects = new ObjectOpenHashSet<>(runtime.platform.getOrDefault(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, SuppressedEffects.DEFAULT).suppressed());
                for (var entry : BuiltInRegistries.MOB_EFFECT.entrySet()) {
                    if (entry.getValue().getCategory() != category) continue;
                    ResourceLocation id = entry.getKey().location();
                    if (suppressed) effects.add(id);
                    else effects.remove(id);
                }
                runtime.platform.set(DEDataComponents.PLATFORM_EFFECT_SUPPRESSION, new SuppressedEffects(effects));
                push(player, PlatformSnapshot.capture(runtime));
            }
        });
    }

    public static void push(ServerPlayer player, PlatformSnapshot snapshot) {
        RPCPacketDistributor.rpcToPlayer(player, SNAPSHOT, snapshot);
    }

    public static void shield(ServerPlayer player) {
        var snapshot = ShieldVisualSnapshot.capture(player);
        RPCPacketDistributor.rpcToTracking(player.serverLevel(), player.chunkPosition(), SHIELD_VISUAL, snapshot);
        RPCPacketDistributor.rpcToPlayer(player, SHIELD_VISUAL, snapshot);
    }

    public static void radar(ServerPlayer player, RadarDelta delta) {
        RPCPacketDistributor.rpcToPlayer(player, RADAR, delta);
    }

    public static void ores(ServerPlayer player, OreSurveyDelta delta) {
        RPCPacketDistributor.rpcToPlayer(player, ORES, delta);
    }

    @RPCPacket(ORE_FILTER)
    public static void oreFilter(RPCSender sender, int index, int operation, String value) {
        ServerPlayer player = sender.asPlayer();
        if (player == null || !WeaponPlatformMenu.isOpen(player) || DomainStasis.frozen(player)) return;
        var runtime = WeaponPlatformTicker.runtime(player);
        if (runtime == null || !ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(PlatformAbility.PROSPECTING.research)) return;
        var entries = new ObjectArrayList<>(runtime.platform.getOrDefault(DEDataComponents.PLATFORM_PROSPECTING, ProspectingFilters.DEFAULT).entries());
        if (operation == 0) {
            if (entries.size() == 64) return;
            entries.add(ProspectingFilters.EMPTY);
        } else {
            if (index < 0 || index >= entries.size()) return;
            if (operation == 1) entries.remove(index);
            else {
                if (operation != 2 && operation != 3 || value.length() > 256) return;
                ResourceLocation id = value.isEmpty() ? null : ResourceLocation.tryParse(value);
                if (!value.isEmpty() && id == null) return;
                if (id != null && (operation == 2 ? !BuiltInRegistries.BLOCK.containsKey(id) : BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id)).isEmpty())) return;
                var previous = entries.get(index);
                if (operation == 2 && previous.tag().isPresent() || operation == 3 && previous.block().isPresent()) return;
                entries.set(index, operation == 2 ? new ProspectingFilters.Entry(Optional.ofNullable(id), Optional.empty()) : new ProspectingFilters.Entry(Optional.empty(), Optional.ofNullable(id)));
            }
        }
        runtime.platform.set(DEDataComponents.PLATFORM_PROSPECTING, new ProspectingFilters(entries));
        push(player, PlatformSnapshot.capture(runtime));
    }

    static @Nullable PlatformRuntime active(@Nullable ServerPlayer player) {
        return player == null || DomainStasis.frozen(player) ? null : WeaponPlatformTicker.runtime(player);
    }

    static @Nullable PlatformRuntime menu(@Nullable ServerPlayer player) {
        var runtime = active(player);
        return runtime != null && WeaponPlatformMenu.isOpen(runtime.player) ? runtime : null;
    }

    @RPCPacket(LOCK)
    public static void lock(RPCSender sender, GunLockAction action) {
        var runtime = active(sender.asPlayer());
        if (runtime == null) return;
        runtime.lock(action);
        push(runtime.player, PlatformSnapshot.capture(runtime));
    }

    @RPCPacket(INPUT)
    public static void input(RPCSender sender, int keys) {
        var runtime = active(sender.asPlayer());
        if (runtime == null || keys < 0 || keys > 127) return;
        var motion = runtime.player.getData(DEAttachments.PLATFORM_MOTION);
        motion.input = keys;
        motion.inputAt = runtime.player.tickCount;
    }

    @RPCPacket(TARGETS)
    public static void targets(RPCSender sender, GunTargetType type) {
        var runtime = menu(sender.asPlayer());
        if (runtime == null) return;
        var platform = runtime.platform;
        platform.set(DEDataComponents.PLATFORM_TARGETS, platform.getOrDefault(DEDataComponents.PLATFORM_TARGETS, GunConfiguration.DEFAULT.targetMask()) ^ type.mask);
        push(runtime.player, PlatformSnapshot.capture(runtime));
    }

    @RPCPacket(REQUEST)
    public static void request(RPCSender sender, Action action) {
        perform(sender.asPlayer(), action);
    }

    public static void perform(@Nullable ServerPlayer source, Action action) {
        var runtime = action.menuRequired ? menu(source) : active(source);
        if (runtime == null) return;
        var player = runtime.player;
        var platform = runtime.platform;
        switch (action) {
            case OPEN -> {
                WeaponPlatformMenu.open(runtime);
                return;
            }
            case RALLY -> {
                if (player.containerMenu != player.inventoryMenu) return;
                runtime.rally();
            }
            case DOMAIN -> StasisDomainSavedData.get(runtime.level.getServer()).toggle(player);
            case REBOOT -> RadixReboot.activate(player);
            case PROTECTION -> platform.set(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, !platform.getOrDefault(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, true));
            case ATTACK -> platform.set(DEDataComponents.PLATFORM_ATTACK_ENABLED, !platform.getOrDefault(DEDataComponents.PLATFORM_ATTACK_ENABLED, true));
            case HUD -> {
                if (!ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(PlatformChipUpgrades.HUD)) return;
                platform.set(DEDataComponents.PLATFORM_HUD_ENABLED, !platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true));
            }
        }
        push(player, PlatformSnapshot.capture(runtime));
    }
}
