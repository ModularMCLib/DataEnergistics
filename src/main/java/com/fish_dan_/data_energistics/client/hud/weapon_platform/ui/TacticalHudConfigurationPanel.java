package com.fish_dan_.data_energistics.client.hud.weapon_platform.ui;

import com.fish_dan_.data_energistics.client.hud.weapon_platform.TacticalHudInteractionScreen;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.PlatformHudDisplay;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.PlatformOptionGroup;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformScrollView;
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
            PlatformOptionGroup.frame(options);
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
            if (!displayed.equals(PlatformClientState.snapshot.systems().hud())) refresh();
        });
        refresh();
    }

    private WeaponPlatformToggleRow createHeading(HudModule module) {
        WeaponPlatformToggleRow heading = new WeaponPlatformToggleRow(Component.translatable(module.translationKey),
                on -> RPCPacketDistributor.rpcToServer(PlatformRpc.HUD_SETTINGS, module.ordinal(), 0, on));
        heading.addClass("platform-hud-module-heading");
        UIElement divider = new UIElement();
        divider.addClass("platform-hud-module-divider");
        divider.setAllowHitTest(false);
        heading.addChild(divider);
        return heading;
    }

    private WeaponPlatformToggleRow createRow(HudModule module, HudField field) {
        WeaponPlatformToggleRow row = new WeaponPlatformToggleRow(Component.translatable(field.translationKey),
                on -> RPCPacketDistributor.rpcToServer(PlatformRpc.HUD_SETTINGS, module.ordinal(), field.flag, on));
        row.addClass("platform-category-option");
        row.addClass("platform-hud-field");
        return row;
    }

    private void refresh() {
        displayed = PlatformClientState.snapshot.systems().hud();
        for (var group : modules) {
            group.heading.toggle.setOn(displayed.visible(group.module), false);
            int flags = displayed.fields().getInt(group.module.ordinal());
            for (var entry : group.fields) entry.row.toggle.setOn((flags & entry.field.flag) != 0, false);
        }
    }

    private record ModuleToggle(HudModule module, WeaponPlatformToggleRow heading, ObjectList<FieldToggle> fields) {}

    private record FieldToggle(HudField field, WeaponPlatformToggleRow row) {}
}
