package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.network.GunSettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle.Frame;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import org.jspecify.annotations.Nullable;

import java.util.function.IntConsumer;

/** The slot stays mounted while its summary switches between an empty socket and a particular weapon. */
final class GunMountRow extends UIElement {

    private final GunHeatBar heat = new GunHeatBar();
    private final Button summary = new Button();
    private final Label name = new Label();
    private final Label form = new Label();
    private final WeaponPlatformSwitch toggle = new WeaponPlatformSwitch();
    private @Nullable GunForm displayed;

    GunMountRow(Player player, ItemSlot item, IntConsumer select) {
        int slot = item.getSlot().getSlotIndex();
        addClass("platform-weapon-row");
        setAllowHitTest(false);
        var mount = new Button();
        mount.noText();
        mount.addClass("platform-mount");
        mount.setOnClick(event -> select.accept(slot));
        var outline = new UIElement();
        outline.addClass("platform-mount-outline");
        outline.setAllowHitTest(false);
        mount.addChild(outline);

        heat.addClass("platform-mount-heat");
        SharedBackpackStyles.standalone(item);
        item.addClass("platform-mount-slot");
        summary.noText();
        summary.addClass("platform-summary");
        Frame.SUMMARY.addTo(summary);
        summary.setOnClick(event -> select.accept(slot));
        WeaponPlatformStyle.label(summary, name, Component.translatable("gui.data_energistics.weapon_platform.empty"), "platform-summary-name");
        WeaponPlatformStyle.label(summary, form, Component.empty(), "platform-summary-form");
        toggle.style(style -> style.tooltips(Component.translatable("gui.data_energistics.weapon_platform.enabled")));
        toggle.setOnSwitchChanged(on -> GunSettingsRpc.Toggle.ENABLED.send(player, slot));
        toggle.addClass("platform-gun-toggle");
        summary.addChild(toggle);
        addChildren(mount, heat, item, summary);
        occupied(false);
    }

    void showSummary(boolean show) {
        summary.setDisplay(show);
    }

    void bind(@Nullable GunSnapshot gun) {
        if (gun == null) {
            if (displayed == null) return;
            displayed = null;
            occupied(false);
            heat.setHeat(0, false);
            name.setValue(Component.translatable("gui.data_energistics.weapon_platform.empty"));
            form.setValue(Component.empty());
            toggle.setOn(false, false);
            return;
        }
        if (displayed == null) occupied(true);
        if (displayed != gun.form()) {
            displayed = gun.form();
            form.setValue(Component.translatable(displayed.translationKey));
        }
        var title = gun.item().getHoverName();
        if (!title.equals(name.getValue())) name.setValue(title);
        heat.setHeat(gun.heat(), gun.overheated());
        toggle.setOn(gun.settings().enabled(), false);
    }

    private void occupied(boolean present) {
        summary.setActive(present);
        toggle.setActive(present);
        toggle.setDisplay(present);
        if (present) summary.addClass("platform-occupied");
        else summary.removeClass("platform-occupied");
    }
}
