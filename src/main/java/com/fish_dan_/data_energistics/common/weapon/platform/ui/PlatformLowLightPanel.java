package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.LowLightVision;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformAbilities;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;

/** Image-intensifier controls expand directly below the requested low-light switch. */
public final class PlatformLowLightPanel extends UIElement {

    private final PlatformPercentageSlider gain;
    private final PlatformPercentageSlider noise;
    private final WeaponPlatformToggleRow automatic;
    private final WeaponPlatformToggleRow infrared;

    public PlatformLowLightPanel() {
        addClass("platform-shield-settings");
        setDisplay(false);
        gain = slider(LowLightVision.Level.GAIN);
        automatic = toggle(LowLightVision.Toggle.AUTOMATIC_BRIGHTNESS);
        noise = slider(LowLightVision.Level.NOISE);
        infrared = toggle(LowLightVision.Toggle.INFRARED_ILLUMINATOR);
        addChildren(gain, automatic, noise, infrared);
    }

    private static PlatformPercentageSlider slider(LowLightVision.Level field) {
        return new PlatformPercentageSlider(field.label, field.minimum, field.maximum, field.displayScale,
                value -> RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.LOW_LIGHT_LEVEL, field, value));
    }

    private static WeaponPlatformToggleRow toggle(LowLightVision.Toggle field) {
        var row = new WeaponPlatformToggleRow(Component.translatable(field.label.toLanguageKey("gui")),
                on -> RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.LOW_LIGHT_SWITCH, field, on));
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
