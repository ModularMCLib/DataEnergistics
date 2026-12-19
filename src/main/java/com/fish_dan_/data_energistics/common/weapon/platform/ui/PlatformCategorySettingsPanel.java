package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.research.item.ItemResearchUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformChipUpgrades;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/** Only the controls on the selected page subscribe to platform snapshots. */
@NullMarked
final class PlatformCategorySettingsPanel extends WeaponPlatformScrollView {

    private final ObjectList<Consumer<PlatformSnapshot>> updates = new ObjectArrayList<>();

    PlatformCategorySettingsPanel(Player player, PlatformSettingCategory category) {
        addClass("platform-category-scroll");
        if (category == PlatformSettingCategory.EFFECTS) {
            verticalContainer.setDisplay(false);
            var effects = new PlatformEffectSettingsPanel(player);
            addChild(effects);
            updates.add(effects::bind);
            return;
        }
        UIElement content = new UIElement();
        content.addClass("platform-category-content");
        addScrollViewChild(content);
        switch (category) {
            case ATTACK -> attack(player, content);
            case DEFENSE -> defense(player, content);
            case MOBILITY -> {
                var flight = new PlatformFlightPanel(player);
                content.addChild(flight);
                updates.add(flight::bind);
                abilities(player, category, content);
            }
            case SUPPORT -> abilities(player, category, content);
            case PROSPECTING -> {
                var prospecting = new PlatformProspectingPanel(player);
                content.addChild(prospecting);
                updates.add(prospecting::bind);
            }
        }
    }

    private void attack(Player player, UIElement content) {
        var title = new Label();
        title.addClass("platform-label");
        title.setValue(Component.translatable("gui.data_energistics.weapon_platform.section.targets"));
        var group = new PlatformOptionGroup(title);
        var targets = new GunTargetOptions("platform-category-option", group::addOptions, type -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(PlatformRpc.REQUEST, PlatformRpc.TARGETS, 0, type.mask);
        });
        var domain = new PlatformDomainPanel(player);
        content.addChildren(group, domain);
        updates.add(snapshot -> targets.bind(snapshot.targetMask(), true));
        updates.add(domain::bind);
    }

    private void defense(Player player, UIElement content) {
        var protection = new WeaponPlatformToggleRow(Component.translatable("gui.data_energistics.weapon_platform.protection"), on -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(PlatformRpc.REQUEST, PlatformRpc.PROTECTION, 0, 0);
        });
        protection.addClass("platform-category-option");
        var shield = new PlatformShieldPanel(player);
        var equipment = new PlatformEquipmentProtectionPanel(player);
        content.addChildren(new PlatformOptionGroup(protection), shield, equipment);
        updates.add(snapshot -> protection.toggle.setOn(snapshot.friendlyProtection(), false));
        updates.add(shield::bind);
        updates.add(equipment::bind);
        abilities(player, PlatformSettingCategory.DEFENSE, content);

        var reboot = new Button();
        reboot.setText(Component.translatable("effect.data_energistics.radix_reboot"));
        reboot.addClasses("platform-action", "platform-category-option");
        reboot.setOnClick(event -> {
            if (player.level().isClientSide) RPCPacketDistributor.rpcToServer(PlatformRpc.REQUEST, PlatformRpc.REBOOT, 0, 0);
        });
        content.addChild(new PlatformOptionGroup(reboot));
        updates.add(snapshot -> reboot.setActive(ItemResearchUpgrades.of(snapshot.chip()).ids().contains(PlatformChipUpgrades.REBOOT) &&
                snapshot.systems().rebootCooldown() == 0));
    }

    private void abilities(Player player, PlatformSettingCategory category, UIElement content) {
        var abilities = new PlatformAbilitiesPanel(player, category);
        content.addChild(abilities);
        updates.add(abilities::bind);
    }

    void bind(PlatformSnapshot snapshot) {
        for (var update : updates) update.accept(snapshot);
    }
}
