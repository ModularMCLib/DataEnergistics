package com.fish_dan_.data_energistics.client.hud.weapon_platform.ui;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.TacticalHudInteractionScreen;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks;
import com.fish_dan_.data_energistics.common.weapon.platform.network.DisplaySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformScrollView;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle.Frame;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformToggleRow;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

/** HUD module visibility and contents within the full platform menu's HUD category. */
public final class TacticalHudConfigurationPanel extends WeaponPlatformScrollView {

    private final ObjectList<ModuleToggle> modules = new ObjectArrayList<>(HudModule.ALL.size());
    private PlatformHudDisplay displayed = PlatformHudDisplay.DEFAULT;
    private PlatformUnlocks unlocks = PlatformUnlocks.NONE;

    public TacticalHudConfigurationPanel() {
        addClass("platform-category-scroll");
        UIElement content = new UIElement();
        content.addClass("platform-category-content");
        Button appearance = new Button();
        appearance.setText(Component.translatable("hud.data_energistics.weapon_platform.appearance"));
        appearance.addClass("platform-action");
        appearance.addClass("platform-hud-appearance-entry");
        appearance.setOnClick(event -> TacticalHudInteractionScreen.open(Minecraft.getInstance(), true));
        content.addChild(appearance);
        for (HudModule module : HudModule.ALL) {
            UIElement group = new UIElement();
            group.addClass("platform-hud-module-group");
            WeaponPlatformToggleRow heading = createHeading(module);
            group.addChild(heading);
            UIElement options = new UIElement();
            options.addClass("platform-hud-module-options");
            Frame.OPTION.addTo(options);
            var fieldRows = new ObjectArrayList<FieldToggle>(module.options.size());
            for (var field : module.options) {
                WeaponPlatformToggleRow row = createRow(module, field);
                fieldRows.add(new FieldToggle(field, row));
                options.addChild(row);
            }
            modules.add(new ModuleToggle(module, heading, fieldRows));
            group.addChild(options);
            content.addChild(group);
        }
        addScrollViewChild(content);
        addEventListener(UIEvents.TICK, event -> {
            var snapshot = PlatformClientState.snapshot;
            if (!displayed.equals(snapshot.systems().hud()) || !unlocks.equals(snapshot.unlocks())) refresh();
        });
        refresh();
    }

    private WeaponPlatformToggleRow createHeading(HudModule module) {
        WeaponPlatformToggleRow heading = new WeaponPlatformToggleRow(Component.translatable(module.translationKey),
                on -> RPCPacketDistributor.rpcToServer(DisplaySettingsRpc.MODULE, module, on));
        heading.addClass("platform-hud-module-heading");
        UIElement divider = new UIElement();
        divider.addClass("platform-hud-module-divider");
        divider.setAllowHitTest(false);
        heading.addChild(divider);
        return heading;
    }

    private WeaponPlatformToggleRow createRow(HudModule module, HudField field) {
        WeaponPlatformToggleRow row = new WeaponPlatformToggleRow(Component.translatable(field.translationKey),
                on -> RPCPacketDistributor.rpcToServer(DisplaySettingsRpc.FIELD, module, field, on));
        row.addClass("platform-category-option");
        row.addClass("platform-hud-field");
        return row;
    }

    private void refresh() {
        var snapshot = PlatformClientState.snapshot;
        displayed = snapshot.systems().hud();
        unlocks = snapshot.unlocks();
        for (var group : modules) {
            boolean available = group.module.available(unlocks);
            group.heading.setActive(available);
            group.heading.toggle.setOn(available && displayed.visible(group.module), false);
            if (group.module == HudModule.TARGETS) {
                group.heading.label.setValue(Component.translatable(available ? group.module.translationKey :
                        "hud.data_energistics.weapon_platform.module.targets_locked"));
            }
            int flags = displayed.fields().getInt(group.module.ordinal());
            for (var entry : group.fields) {
                entry.row.setActive(available);
                entry.row.toggle.setOn(available && (flags & entry.field.flag) != 0, false);
            }
        }
    }

    private record ModuleToggle(HudModule module, WeaponPlatformToggleRow heading, ObjectList<FieldToggle> fields) {}

    private record FieldToggle(HudField field, WeaponPlatformToggleRow row) {}
}
