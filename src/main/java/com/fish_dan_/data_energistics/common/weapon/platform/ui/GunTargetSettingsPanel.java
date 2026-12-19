package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

/** Item-owned automatic targeting settings in the unused left side of an attack gun's details. */
final class GunTargetSettingsPanel extends UIElement {

    private final WeaponPlatformToggleRow inherit;
    private final GunTargetOptions targets;

    GunTargetSettingsPanel(Player player, IntSupplier selected) {
        addClass("platform-gun-target-settings");
        inherit = new WeaponPlatformToggleRow(Component.translatable("gui.data_energistics.weapon_platform.inherit_targets"), on -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(PlatformRpc.REQUEST, PlatformRpc.GUN_INHERIT_TARGETS, selected.getAsInt(), 0);
        });
        inherit.addClass("platform-gun-target-option");
        addChild(inherit);
        targets = new GunTargetOptions("platform-gun-target-option", this::addChild, type -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(PlatformRpc.REQUEST, PlatformRpc.GUN_TARGETS, selected.getAsInt(), type.mask);
        });
    }

    void bind(@Nullable GunSnapshot gun, int inheritedMask) {
        if (gun == null || gun.form() == GunForm.MEDICAL) {
            setDisplay(false);
            return;
        }
        setDisplay(true);
        var settings = gun.settings();
        inherit.toggle.setOn(settings.inheritTargets(), false);
        targets.bind(settings.inheritTargets() ? inheritedMask : settings.targetMask(), !settings.inheritTargets());
    }
}
