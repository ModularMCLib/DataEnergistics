package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.StasisDomainSavedData;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.ThermalPalette;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.DisarmProtection;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.LowLightVision;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformAbilities;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;

import java.util.function.UnaryOperator;

/** Server-side edits apply to the current platform, subject to its chip research and menu lifetime. */
public final class AbilitySettingsRpc {

    public static final String LOW_LIGHT_LEVEL = "data_energistics:weapon_platform_low_light_level";
    public static final String LOW_LIGHT_SWITCH = "data_energistics:weapon_platform_low_light_switch";
    public static final String DISARM = "data_energistics:weapon_platform_disarm";

    private static final String ABILITY = "data_energistics:weapon_platform_ability";
    public static final String FLIGHT_SPEED = "data_energistics:weapon_platform_flight_speed";
    public static final String FLIGHT_TOGGLE = "data_energistics:weapon_platform_flight_toggle";
    public static final String PALETTE = "data_energistics:weapon_platform_thermal_palette";
    public static final String SCAN_RADIUS = "data_energistics:weapon_platform_scan_radius";
    public static final String DOMAIN_SIZE = "data_energistics:weapon_platform_domain_size";

    private AbilitySettingsRpc() {}

    public enum Speed {
        NORMAL,
        MAXIMUM
    }

    public enum FlightToggle {
        PERMANENT,
        INERTIA_CANCELLATION
    }

    public static void request(Player player, PlatformAbility ability) {
        if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(ABILITY, ability);
    }

    @RPCPacket(ABILITY)
    public static void receive(RPCSender sender, PlatformAbility ability) {
        toggle(sender.asPlayer(), ability);
    }

    public static void toggle(@Nullable ServerPlayer source, PlatformAbility ability) {
        var runtime = ability == PlatformAbility.PROSPECTING ? PlatformRpc.active(source) : PlatformRpc.menu(source);
        if (runtime == null || !ability.available(ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids())) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_ABILITIES, PlatformAbilities.DEFAULT);
        var player = runtime.player;
        if (ability == PlatformAbility.NOCLIP && current.enabled(ability) && !runtime.level.noCollision(player, player.getBoundingBox().deflate(0.01))) return;
        save(runtime, current.toBuilder().enabled(current.enabled() ^ ability.flag).build());
    }

    @RPCPacket(FLIGHT_SPEED)
    public static void speed(RPCSender sender, Speed speed, float blocksPerTick) {
        if (!(blocksPerTick >= 0.28f && blocksPerTick <= 5)) return;
        edit(sender, PlatformAbility.FLIGHT.research, settings -> switch (speed) {
            case NORMAL -> settings.toBuilder().normalFlightSpeed(blocksPerTick).build();
            case MAXIMUM -> settings.toBuilder().maximumFlightSpeed(blocksPerTick).build();
        });
    }

    @RPCPacket(FLIGHT_TOGGLE)
    public static void flight(RPCSender sender, FlightToggle field, boolean enabled) {
        switch (field) {
            case PERMANENT -> edit(sender, PlatformAbility.FLIGHT.research, settings -> settings.toBuilder().permanentFlight(enabled).build());
            case INERTIA_CANCELLATION -> edit(sender, PlatformChipUpgrades.INERTIA_CANCELLATION, settings -> settings.toBuilder().inertiaCancellation(enabled).build());
        }
    }

    @RPCPacket(PALETTE)
    public static void palette(RPCSender sender, ThermalPalette palette) {
        edit(sender, PlatformAbility.THERMAL_IMAGING.research, settings -> settings.toBuilder().thermalPalette(palette).build());
    }

    @RPCPacket(SCAN_RADIUS)
    public static void radius(RPCSender sender, int radius) {
        if (radius < 16 || radius > 384) return;
        edit(sender, PlatformAbility.PROSPECTING.research, settings -> settings.toBuilder().scanRadius(radius).build());
    }

    @RPCPacket(DOMAIN_SIZE)
    public static void expansion(RPCSender sender, boolean expanded) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        if (runtime == null) return;
        var research = ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids();
        if (!PlatformAbility.DOMAIN.available(research) || expanded && !research.contains(StasisDomainSavedData.EXPANSION)) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_ABILITIES, PlatformAbilities.DEFAULT);
        save(runtime, current.toBuilder().domainChunks(expanded ? 5 : 3).build());
    }

    @RPCPacket(LOW_LIGHT_LEVEL)
    public static void level(RPCSender sender, LowLightVision.Level field, float value) {
        if (!(value >= field.minimum && value <= field.maximum)) return;
        edit(sender, PlatformAbility.LOW_LIGHT_VISION.research, settings -> settings.toBuilder()
                .lowLight(settings.lowLight().withLevel(field, value)).build());
    }

    @RPCPacket(LOW_LIGHT_SWITCH)
    public static void visionSwitch(RPCSender sender, LowLightVision.Toggle field, boolean enabled) {
        edit(sender, PlatformAbility.LOW_LIGHT_VISION.research, settings -> settings.toBuilder()
                .lowLight(settings.lowLight().withToggle(field, enabled)).build());
    }

    @RPCPacket(DISARM)
    public static void protection(RPCSender sender, DisarmProtection.Group group, boolean enabled) {
        edit(sender, PlatformChipUpgrades.DISARM_PROTECTION, settings -> settings.toBuilder()
                .equipmentProtection(settings.equipmentProtection().withGroup(group, enabled)).build());
    }

    private static void edit(RPCSender sender, ResourceLocation research, UnaryOperator<PlatformAbilities> update) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        if (runtime == null || !ItemResearchUpgrades.of(runtime.inventory.getStackInSlot(WeaponPlatformInventory.CHIP_SLOT)).ids().contains(research)) return;
        var current = runtime.platform.getOrDefault(DEDataComponents.PLATFORM_ABILITIES, PlatformAbilities.DEFAULT);
        save(runtime, update.apply(current));
    }

    private static void save(PlatformRuntime runtime, PlatformAbilities settings) {
        runtime.platform.set(DEDataComponents.PLATFORM_ABILITIES, settings);
        PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
    }
}
