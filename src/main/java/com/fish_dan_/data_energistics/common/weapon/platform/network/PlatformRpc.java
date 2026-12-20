package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.client.render.overlay.PlatformOreRenderer;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.data.DEAttachments;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.effect.reboot.RadixReboot;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.DomainStasis;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.StasisDomainSavedData;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunLockAction;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;
import com.fish_dan_.data_energistics.common.weapon.platform.prospecting.OreSurveyDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarDelta;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.RadarSweep;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.ShieldVisualSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.WeaponPlatformTicker;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformMenu;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.server.level.ServerPlayer;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** LDLib2 RPC boundary. Settings are accepted only for the equipped platform's complete menu. */
public final class PlatformRpc {

    private static final PlatformUpdate<PlatformSnapshot> SNAPSHOT = new PlatformUpdate<>("data_energistics:weapon_platform_snapshot",
            PlatformSnapshot.STREAM_CODEC, snapshot -> PlatformClientState.accept(snapshot));
    private static final PlatformUpdate<RadarDelta> RADAR = new PlatformUpdate<>("data_energistics:weapon_platform_radar",
            RadarDelta.STREAM_CODEC, delta -> PlatformClientState.radar(delta));
    private static final PlatformUpdate<RadarSweep> ECHOES = new PlatformUpdate<>("data_energistics:weapon_platform_echoes",
            RadarSweep.STREAM_CODEC, returns -> PlatformClientState.echoes = returns);
    private static final PlatformUpdate<OreSurveyDelta> ORES = new PlatformUpdate<>("data_energistics:weapon_platform_ores",
            OreSurveyDelta.STREAM_CODEC, delta -> PlatformOreRenderer.accept(delta));
    private static final PlatformUpdate<ShieldVisualSnapshot> SHIELD_VISUAL = new PlatformUpdate<>("data_energistics:weapon_platform_shield_visual",
            ShieldVisualSnapshot.STREAM_CODEC, snapshot -> PlatformClientState.shields.put(snapshot.entity(), snapshot));

    private static final String REQUEST = "data_energistics:weapon_platform_request";
    public static final String LOCK = "data_energistics:weapon_platform_lock";
    public static final String INPUT = "data_energistics:weapon_platform_input";
    public static final String TARGETS = "data_energistics:weapon_platform_targets";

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

        public void send() {
            RPCPacketDistributor.rpcToServer(REQUEST, this);
        }
    }

    public static void register() {
        DomainRpc.register();
        SHIELD_VISUAL.register();
        ORES.register();
        RADAR.register();
        ECHOES.register();
        SNAPSHOT.register();
    }

    public static void push(ServerPlayer player, PlatformSnapshot snapshot) {
        SNAPSHOT.send(player, snapshot);
    }

    public static void shield(ServerPlayer player) {
        var snapshot = ShieldVisualSnapshot.capture(player);
        SHIELD_VISUAL.track(player, snapshot);
        SHIELD_VISUAL.send(player, snapshot);
    }

    public static void shield(ServerPlayer observer, ServerPlayer owner) {
        SHIELD_VISUAL.send(observer, ShieldVisualSnapshot.capture(owner));
    }

    public static void radar(ServerPlayer player, RadarDelta delta) {
        RADAR.send(player, delta);
    }

    public static void echoes(ServerPlayer player, RadarSweep returns) {
        ECHOES.send(player, returns);
    }

    public static void ores(ServerPlayer player, OreSurveyDelta delta) {
        ORES.send(player, delta);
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
            case OPEN -> WeaponPlatformMenu.open(player);
            case RALLY -> {
                if (player.containerMenu != player.inventoryMenu) return;
                runtime.rally();
            }
            case DOMAIN -> StasisDomainSavedData.get(runtime.level.getServer()).toggle(player);
            case REBOOT -> RadixReboot.activate(player);
            case PROTECTION -> platform.set(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, !platform.getOrDefault(DEDataComponents.PLATFORM_FRIENDLY_PROTECTION, true));
            case ATTACK -> platform.set(DEDataComponents.PLATFORM_ATTACK_ENABLED, !platform.getOrDefault(DEDataComponents.PLATFORM_ATTACK_ENABLED, true));
            case HUD -> {
                if (!runtime.inventory.upgrades().unlocks.has(Feature.TACTICAL_HUD)) return;
                platform.set(DEDataComponents.PLATFORM_HUD_ENABLED, !platform.getOrDefault(DEDataComponents.PLATFORM_HUD_ENABLED, true));
            }
        }
        push(player, PlatformSnapshot.capture(runtime));
    }
}
