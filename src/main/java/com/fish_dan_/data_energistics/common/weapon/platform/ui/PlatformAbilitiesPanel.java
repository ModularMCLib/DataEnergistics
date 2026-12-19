package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformAbility;
import com.fish_dan_.data_energistics.common.weapon.platform.model.ThermalPalette;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.function.Consumer;

/** Player support, mobility and vision switches share the equipment menu's native toggle component. */
final class PlatformAbilitiesPanel extends UIElement {

    private final ObjectList<Consumer<PlatformSnapshot>> updates;
    private ThermalPalette selectedPalette = ThermalPalette.WHITE_HOT;

    PlatformAbilitiesPanel(PlatformSettingCategory category) {
        addClass("platform-shield-settings");
        updates = new ObjectArrayList<>(category.toggles.size());
        for (var ability : category.toggles) {
            var row = new WeaponPlatformToggleRow(Component.translatable(ability.translationKey), on -> AbilitySettingsRpc.request(ability));
            row.addClass("platform-category-option");
            row.style(style -> style.tooltips(Component.translatable(ability.descriptionKey)));
            var group = new PlatformOptionGroup(row);
            addChild(group);
            switch (ability) {
                case LOW_LIGHT_VISION -> {
                    var controls = new PlatformLowLightPanel();
                    group.addOptions(controls).setOptionsVisible(false);
                    updates.add(snapshot -> {
                        boolean researched = bindToggle(row, ability, snapshot);
                        group.setOptionsVisible(controls.bind(snapshot.systems().settings(), researched));
                    });
                }
                case THERMAL_IMAGING -> {
                    var palette = new Button();
                    palette.addClasses("platform-action", "platform-category-option");
                    palette.setOnClick(event -> RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.PALETTE,
                            ThermalPalette.ALL.get((selectedPalette.ordinal() + 1) % ThermalPalette.ALL.size())));
                    group.addOptions(palette);
                    updates.add(snapshot -> {
                        boolean researched = bindToggle(row, ability, snapshot);
                        palette.setActive(researched);
                        selectedPalette = snapshot.systems().settings().thermalPalette();
                        palette.setText(Component.translatable("gui.data_energistics.weapon_platform.thermal_palette",
                                Component.translatable(selectedPalette.translationKey)));
                    });
                }
                default -> updates.add(snapshot -> bindToggle(row, ability, snapshot));
            }
        }
    }

    private static boolean bindToggle(WeaponPlatformToggleRow row, PlatformAbility ability, PlatformSnapshot snapshot) {
        boolean researched = snapshot.unlocks().has(ability);
        row.setActive(researched);
        row.toggle.setOn(snapshot.systems().settings().enabled(ability), false);
        return researched;
    }

    void bind(PlatformSnapshot snapshot) {
        for (var update : updates) update.accept(snapshot);
    }
}
