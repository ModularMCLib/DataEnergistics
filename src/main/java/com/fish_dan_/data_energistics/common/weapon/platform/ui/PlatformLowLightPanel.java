package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.LowLightVision;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformAbilities;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Image-intensifier controls expand directly below the requested low-light switch. */
public final class PlatformLowLightPanel extends UIElement {

    private final PlatformPercentageSlider gain;
    private final PlatformPercentageSlider noise;
    private final WeaponPlatformToggleRow automatic;
    private final WeaponPlatformToggleRow infrared;

    public PlatformLowLightPanel(Player player) {
        addClass("platform-shield-settings");
        setDisplay(false);
        gain = slider(player, LowLightVision.Level.GAIN);
        automatic = toggle(player, LowLightVision.Toggle.AUTOMATIC_BRIGHTNESS);
        noise = slider(player, LowLightVision.Level.NOISE);
        infrared = toggle(player, LowLightVision.Toggle.INFRARED_ILLUMINATOR);
        addChildren(gain, automatic, noise, infrared);
    }

    private static PlatformPercentageSlider slider(Player player, LowLightVision.Level field) {
        return new PlatformPercentageSlider(field.label, field.minimum, field.maximum, field.displayScale, value -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.LOW_LIGHT_LEVEL, field, value);
        });
    }

    private static WeaponPlatformToggleRow toggle(Player player, LowLightVision.Toggle field) {
        var row = new WeaponPlatformToggleRow(Component.translatable(field.label.toLanguageKey("gui")), on -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.LOW_LIGHT_SWITCH, field, on);
        });
        row.addClass("platform-category-option");
        row.style(style -> style.tooltips(Component.translatable(field.label.toLanguageKey("gui", "description"))));
        return row;
    }

    public boolean bind(PlatformAbilities settings, boolean researched) {
        boolean visible = researched && settings.enabled(PlatformAbility.LOW_LIGHT_VISION);
        setDisplay(visible);
        LowLightVision selected = settings.lowLight();
        gain.bind(selected.gain(), researched);
        automatic.toggle.setOn(selected.automaticBrightness(), false);
        noise.bind(selected.noise(), researched);
        infrared.toggle.setOn(selected.infraredIlluminator(), false);
        return visible;
    }
}
