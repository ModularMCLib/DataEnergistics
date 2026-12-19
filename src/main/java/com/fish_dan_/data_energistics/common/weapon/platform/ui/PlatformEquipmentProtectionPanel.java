package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.network.AbilitySettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.DisarmProtection.Group;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Research-gated protection defaults to the platform; extra groups remain independent user choices. */
public final class PlatformEquipmentProtectionPanel extends UIElement {

    private final WeaponPlatformToggleRow[] rows = new WeaponPlatformToggleRow[Group.ALL.size()];

    public PlatformEquipmentProtectionPanel(Player player) {
        addClass("platform-shield-settings");
        for (var group : Group.ALL) {
            var row = new WeaponPlatformToggleRow(Component.translatable(group.translationKey), on -> {
                if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(AbilitySettingsRpc.DISARM, group, on);
            });
            row.addClass("platform-category-option");
            rows[group.ordinal()] = row;
        }
        var options = new PlatformOptionGroup(rows[Group.ENABLED.ordinal()]);
        for (var group : Group.ALL) if (group != Group.ENABLED) options.addOptions(rows[group.ordinal()]);
        addChild(options);
        style(style -> style.tooltips(Component.translatable("research.data_energistics.biochip.specialized.weapon_platform.disarm_protection.description")));
    }

    public void bind(PlatformSnapshot snapshot) {
        boolean researched = ItemResearchUpgrades.of(snapshot.chip()).ids().contains(PlatformChipUpgrades.DISARM_PROTECTION);
        setDisplay(researched);
        var settings = snapshot.systems().settings().equipmentProtection();
        for (var group : Group.ALL) {
            var row = rows[group.ordinal()];
            row.setActive(researched && (group == Group.ENABLED || settings.enabled()));
            row.toggle.setOn(settings.enabled(group), false);
        }
    }
}
