package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.runtime.PlatformRuntime;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/** Per-slot edits use the item currently installed on the server, even if it changed after the menu was drawn. */
public final class GunSettingsRpc {

    private static final String TOGGLE = "data_energistics:weapon_platform_gun_toggle";
    private static final String AMMUNITION = "data_energistics:weapon_platform_gun_ammunition";
    private static final String TARGET = "data_energistics:weapon_platform_gun_target";

    private GunSettingsRpc() {}

    public enum Toggle {

        ENABLED,
        SUPPORT_SELF,
        SUPPORT_TEAM,
        INHERIT_TARGETS;

        public void send(Player player, int slot) {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(TOGGLE, slot, this);
        }
    }

    public static void selectAmmunition(Player player, int slot, GunAmmunition ammunition) {
        if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AMMUNITION, slot, ammunition);
    }

    public static void toggleTarget(Player player, int slot, GunTargetType type) {
        if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(TARGET, slot, type);
    }

    @RPCPacket(TOGGLE)
    public static void toggle(RPCSender sender, int slot, Toggle option) {
        var gun = selected(sender, slot);
        if (gun == null) return;
        if (option != Toggle.ENABLED && gun.medical() != (option == Toggle.SUPPORT_SELF || option == Toggle.SUPPORT_TEAM)) return;
        var settings = gun.settings;
        gun.save(switch (option) {
            case ENABLED -> settings.toBuilder().enabled(!settings.enabled()).build();
            case SUPPORT_SELF -> settings.toBuilder().supportSelf(!settings.supportSelf()).build();
            case SUPPORT_TEAM -> settings.toBuilder().supportTeam(!settings.supportTeam()).build();
            case INHERIT_TARGETS -> settings.toBuilder().inheritTargets(!settings.inheritTargets())
                    .targetMask(settings.targetsInitialized() ? settings.targetMask() : gun.runtime.platform.getOrDefault(DEDataComponents.PLATFORM_TARGETS, GunConfiguration.DEFAULT.targetMask()))
                    .targetsInitialized(true).build();
        });
    }

    @RPCPacket(AMMUNITION)
    public static void ammunition(RPCSender sender, int slot, GunAmmunition ammunition) {
        var gun = selected(sender, slot);
        if (gun == null || gun.medical() || ammunition == GunAmmunition.AE) return;
        gun.save(gun.settings.toBuilder().ammunition(ammunition == gun.settings.ammunition() ? GunAmmunition.AE : ammunition).build());
    }

    @RPCPacket(TARGET)
    public static void target(RPCSender sender, int slot, GunTargetType type) {
        var gun = selected(sender, slot);
        if (gun == null || gun.medical() || gun.settings.inheritTargets()) return;
        gun.save(gun.settings.toBuilder().targetMask(gun.settings.targetMask() ^ type.mask).build());
    }

    private static @Nullable Selection selected(RPCSender sender, int slot) {
        var runtime = PlatformRpc.menu(sender.asPlayer());
        if (runtime == null || slot < 0 || slot >= runtime.inventory.upgrades().capacity) return null;
        var gun = runtime.inventory.getStackInSlot(slot);
        return gun.isEmpty() ? null : new Selection(runtime, slot, gun, gun.getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT));
    }

    private record Selection(PlatformRuntime runtime, int slot, ItemStack item, GunConfiguration settings) {

        boolean medical() {
            return GunForm.of(item) == GunForm.MEDICAL;
        }

        void save(GunConfiguration updated) {
            item.set(DEDataComponents.GUN_SETTINGS, updated);
            runtime.inventory.setStackInSlot(slot, item);
            PlatformRpc.push(runtime.player, PlatformSnapshot.capture(runtime));
        }
    }
}
