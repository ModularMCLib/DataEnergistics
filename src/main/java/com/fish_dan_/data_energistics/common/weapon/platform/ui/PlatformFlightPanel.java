package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc.FlightToggle;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc.Speed;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class PlatformFlightPanel extends UIElement {

    private final TextField normal = new TextField();
    private final TextField maximum = new TextField();
    private final WeaponPlatformToggleRow enabled;
    private final WeaponPlatformToggleRow permanent;
    private final WeaponPlatformToggleRow inertia;

    public PlatformFlightPanel(Player player) {
        addClass("platform-shield-settings");
        enabled = new WeaponPlatformToggleRow(Component.translatable(PlatformAbility.FLIGHT.translationKey), on -> AbilitySettingsRpc.request(player, PlatformAbility.FLIGHT));
        enabled.addClass("platform-category-option");
        permanent = new WeaponPlatformToggleRow(Component.translatable("gui.data_energistics.weapon_platform.permanent_flight"), on -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.FLIGHT_TOGGLE, FlightToggle.PERMANENT, on);
        });
        permanent.addClass("platform-category-option");
        inertia = new WeaponPlatformToggleRow(Component.translatable("gui.data_energistics.weapon_platform.inertia_cancellation"), on -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.FLIGHT_TOGGLE, FlightToggle.INERTIA_CANCELLATION, on);
        });
        inertia.addClass("platform-category-option");
        PlatformOptionGroup group = new PlatformOptionGroup(enabled).addOptions(permanent, inertia);
        addSpeed(group, player, normal, "gui.data_energistics.weapon_platform.normal_flight_speed", Speed.NORMAL);
        addSpeed(group, player, maximum, "gui.data_energistics.weapon_platform.maximum_flight_speed", Speed.MAXIMUM);
        addChild(group);
    }

    private void addSpeed(PlatformOptionGroup group, Player player, TextField field, String label, Speed setting) {
        Label name = new Label();
        name.setValue(Component.translatable(label));
        name.addClasses("platform-label", "platform-shield-status");
        field.addClasses("platform-editor-input", "platform-shield-color");
        field.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (!field.isActive() || event.keyCode != GLFW.GLFW_KEY_ENTER && event.keyCode != GLFW.GLFW_KEY_KP_ENTER) return;
            String value = field.getValue();
            if (value.matches("[0-9]{1,3}(\\.[0-9]{1,2})?")) {
                double speed = Double.parseDouble(value);
                if (speed >= 5.6 && speed <= 100 && player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.FLIGHT_SPEED, setting, (float) (speed / 20));
            }
            event.stopPropagation();
        });
        group.addOptions(name, field);
    }

    public void bind(PlatformSnapshot snapshot) {
        var research = ItemResearchUpgrades.of(snapshot.chip()).ids();
        boolean researched = research.contains(PlatformAbility.FLIGHT.research);
        enabled.setActive(researched);
        enabled.toggle.setOn(snapshot.systems().settings().enabled(PlatformAbility.FLIGHT), false);
        permanent.setActive(researched);
        permanent.toggle.setOn(snapshot.systems().settings().permanentFlight(), false);
        inertia.setActive(researched && research.contains(PlatformChipUpgrades.INERTIA_CANCELLATION));
        inertia.toggle.setOn(snapshot.systems().settings().inertiaCancellation(), false);
        normal.setActive(researched);
        maximum.setActive(researched);
        if (!normal.isFocused()) normal.setValue(String.format(Locale.ROOT, "%.2f", snapshot.systems().settings().normalFlightSpeed() * 20), false);
        if (!maximum.isFocused()) maximum.setValue(String.format(Locale.ROOT, "%.2f", snapshot.systems().settings().maximumFlightSpeed() * 20), false);
    }
}
