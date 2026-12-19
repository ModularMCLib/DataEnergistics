package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.api.gui.style.DEStylesheets;
import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.ui.TacticalHudConfigurationPanel;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.network.GunSettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle.Frame;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration.WeaponConfigurationBindings;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration.WeaponConfigurationPanel;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Switch;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

import static com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle.label;

/** The reference layout is constructed from LDLib2 styles and scaled with all its native slots as one tree. */
final class WeaponPlatformUi {

    private final UIElement root = new UIElement();
    private final UIElement canvas = new UIElement();
    private final WeaponPlatformScrollView weapons = new WeaponPlatformScrollView();
    private final WeaponPlatformScrollView configurationScroll = new WeaponPlatformScrollView();
    private final UIElement details = new UIElement();
    private final UIElement settingsDetails = new UIElement();
    private final UIElement connection = new UIElement();
    private final UIElement configurationHost = new UIElement();
    private final GunMountRow[] rows = new GunMountRow[WeaponPlatformInventory.CHIP_SLOT];
    private final @Nullable GunSnapshot[] mounted = new GunSnapshot[rows.length];
    private final Label configurationTitle = new Label();
    private final Label categoryTitle = new Label();
    private final WeaponPlatformSwitch enabled = new WeaponPlatformSwitch();
    private final WeaponPlatformSwitch supportSelf = new WeaponPlatformSwitch();
    private final WeaponPlatformSwitch supportTeam = new WeaponPlatformSwitch();
    private final Label supportSelfName = new Label();
    private final Label supportTeamName = new Label();
    private final WeaponPlatformSettingsPanel settings;
    private final GunTargetSettingsPanel gunTargets;
    private @Nullable ConfiguredWeapon configuration;
    private PlatformSnapshot snapshot = PlatformSnapshot.EMPTY;
    private int selected;
    private boolean expanded;
    private @Nullable PlatformSettingCategory category;
    private @Nullable WeaponPlatformScrollView categoryScroll;

    private WeaponPlatformUi(Player player, ItemSlot[] slots) {
        canvas.addClass("platform-window");
        root.addChild(canvas);
        UIElement surface = new UIElement();
        surface.addClass("platform-window-surface");
        surface.setAllowHitTest(false);
        canvas.addChild(surface);
        Frame.ASSEMBLY.addTo(canvas);
        label(canvas, new Label(), Component.translatable("item.data_energistics.digital_weapon_platform"),
                "platform-window-title");
        UIElement weaponFrame = createWeaponFrame();
        canvas.addChild(weaponFrame);
        UIElement configurationTab = new UIElement();
        configurationTab.addClass("platform-configuration-tab");
        label(configurationTab, configurationTitle,
                Component.translatable("gui.data_energistics.weapon_platform.weapon_configuration"),
                "platform-configuration-title");
        configurationTitle.setAllowHitTest(true);
        canvas.addChild(configurationTab);

        var weaponRows = new UIElement();
        weapons.addClass("platform-weapons");
        weapons.addScrollViewChild(weaponRows);
        weapons.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (!expanded && category == null) return;
            WeaponPlatformScrollView scroll = expanded ? configurationScroll : categoryScroll;
            if (scroll != null) scroll.verticalScroller.scrollByWheel(event.deltaY);
            event.stopImmediatePropagation();
        }, true);
        weaponRows.addClass("platform-weapon-rows");
        canvas.addChild(weapons);
        UIElement weaponFrameCover = createWeaponFrameCover();
        canvas.addChild(weaponFrameCover);
        for (int slot = 0; slot < rows.length; slot++) {
            rows[slot] = new GunMountRow(slots[slot], this::select);
            weaponRows.addChild(rows[slot]);
        }
        weaponRows.addEventListener(UIEvents.LAYOUT_CHANGED, event -> updateConnection());
        weapons.viewContainer.addEventListener(UIEvents.LAYOUT_CHANGED, event -> updateConnection());
        details.addClass("platform-details");
        settingsDetails.addClass("platform-details");
        for (UIElement panel : new UIElement[] { details, settingsDetails }) {
            UIElement topConnection = new UIElement();
            topConnection.addClass("platform-configuration-top-connection");
            topConnection.setAllowHitTest(false);
            Frame.CONFIGURATION.addTo(topConnection);
            panel.addChild(topConnection);
            panel.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                if (event.button != 1) return;
                for (UIElement element = event.target; element != null && element != panel; element = element.getParent()) {
                    if (element instanceof Button || element instanceof Switch || element instanceof TextField) return;
                }
                expanded = false;
                category = null;
                refresh();
                event.stopPropagation();
            });
        }
        enabled.style(style -> style.tooltips(Component.translatable("gui.data_energistics.weapon_platform.enabled")));
        enabled.setOnSwitchChanged(on -> GunSettingsRpc.Toggle.ENABLED.send(selected));
        enabled.addClass("platform-gun-toggle");
        UIElement weaponConfiguration = new UIElement();
        weaponConfiguration.addClass("platform-weapon-details-content");
        weaponConfiguration.addChild(enabled);
        configurationScroll.addClass("platform-weapon-configuration-scroll");
        configurationScroll.addScrollViewChild(weaponConfiguration);
        details.addChild(configurationScroll);
        configurationHost.addClass("platform-configuration-host");
        configurationHost.setAllowHitTest(false);
        weaponConfiguration.addChild(configurationHost);
        gunTargets = new GunTargetSettingsPanel(() -> selected);
        weaponConfiguration.addChild(gunTargets);
        label(weaponConfiguration, supportSelfName,
                Component.translatable("gui.data_energistics.weapon_platform.support_self_short"),
                "platform-support-self-name");
        label(weaponConfiguration, supportTeamName,
                Component.translatable("gui.data_energistics.weapon_platform.support_team_short"),
                "platform-support-team-name");
        supportSelf.style(style -> style.tooltips(Component.translatable("gui.data_energistics.weapon_platform.support_self")));
        supportTeam.style(style -> style.tooltips(Component.translatable("gui.data_energistics.weapon_platform.support_team")));
        supportSelf.setOnSwitchChanged(on -> GunSettingsRpc.Toggle.SUPPORT_SELF.send(selected));
        supportTeam.setOnSwitchChanged(on -> GunSettingsRpc.Toggle.SUPPORT_TEAM.send(selected));
        supportSelf.addClass("platform-support-self-toggle");
        supportTeam.addClass("platform-support-team-toggle");
        weaponConfiguration.addChildren(supportSelf, supportTeam);
        canvas.addChild(details);

        connection.addClass("platform-configuration-connection");
        connection.setAllowHitTest(false);
        Frame.CONNECTION.addTo(connection);
        canvas.addChild(connection);
        label(settingsDetails, categoryTitle, Component.empty(), "platform-category-title");
        var back = new Button();
        back.setText(Component.translatable("gui.back"));
        back.addClass("platform-action");
        back.addClass("platform-category-back");
        back.setOnClick(event -> {
            category = null;
            refresh();
        });
        settingsDetails.addChild(back);
        canvas.addChild(settingsDetails);
        settings = new WeaponPlatformSettingsPanel(slots[WeaponPlatformInventory.CHIP_SLOT], selectedCategory -> {
            expanded = false;
            if (category == selectedCategory) category = null;
            else {
                category = selectedCategory;
                if (categoryScroll != null) settingsDetails.removeChild(categoryScroll);
                categoryScroll = category == PlatformSettingCategory.HUD ? new TacticalHudConfigurationPanel() :
                        new PlatformCategorySettingsPanel(player, category);
                settingsDetails.addChild(categoryScroll);
            }
            refresh();
        });
        canvas.addChild(settings);

        InventorySlots backpack = new InventorySlots();
        SharedBackpackStyles.inventory(backpack);
        backpack.addClass("platform-backpack");
        canvas.addChild(backpack);
    }

    private UIElement createWeaponFrame() {
        UIElement weaponFrame = new UIElement();
        weaponFrame.addClass("platform-weapon-frame");
        weaponFrame.setAllowHitTest(false);
        Frame.WEAPON.addTo(weaponFrame);
        return weaponFrame;
    }

    private UIElement createWeaponFrameCover() {
        UIElement weaponFrameCover = new UIElement();
        weaponFrameCover.addClass("platform-weapon-frame");
        weaponFrameCover.addClass("platform-weapon-frame-cover");
        weaponFrameCover.setAllowHitTest(false);
        Frame.COVER.addTo(weaponFrameCover);
        return weaponFrameCover;
    }

    static ModularUI create(Player player, ItemSlot[] slots) {
        var view = new WeaponPlatformUi(player, slots);
        view.root.addEventListener(UIEvents.TICK, event -> {
            var current = PlatformClientState.snapshot;
            if (view.snapshot != current) view.apply(current);
        });
        var ui = UI.of(view.root, ObjectList.of(DEStylesheets.SHARED_BACKPACK.get(), DEStylesheets.WEAPON_PLATFORM.get()),
                view::resize);
        view.apply(PlatformClientState.snapshot);
        return ModularUI.of(ui, player);
    }

    private Size resize(Size viewport) {
        float scale = 0.70f *
                Math.clamp(Math.min((viewport.getWidth() - 16) / 256f, (viewport.getHeight() - 16) / 207f), 0.25f, 2);
        int width = Math.round(256 * scale), height = Math.round(207 * scale);
        root.layout(style -> style.width(width).height(height));
        canvas.style(style -> style.transform2D(Transform2D.identity().pivot(0, 0).scale(scale)));
        return Size.of(width, height);
    }

    private void select(int slot) {
        selected = slot;
        category = null;
        expanded = true;
        refresh();
    }

    private void apply(PlatformSnapshot value) {
        snapshot = value;
        if (selected >= value.capacity()) selected = 0;
        if (!value.hud() && category == PlatformSettingCategory.HUD) category = null;
        Arrays.fill(mounted, null);
        for (var gun : value.guns()) mounted[gun.slot()] = gun;
        for (int slot = 0; slot < rows.length; slot++) {
            rows[slot].setDisplay(slot < value.capacity());
            rows[slot].bind(mounted[slot]);
        }
        refresh();
    }

    private void refresh() {
        var active = mounted[selected];
        if (active == null) expanded = false;
        else if (expanded) configure(active);
        details.setDisplay(expanded);
        settingsDetails.setDisplay(category != null);
        boolean configuring = expanded || category != null;
        if (configuring) weapons.addClass("platform-configuring");
        else weapons.removeClass("platform-configuring");
        for (var row : rows) row.showSummary(!configuring);

        if (category == null && active != null) {
            configurationTitle.style(style -> style.tooltips(active.item().getHoverName(),
                    Component.translatable(active.form().translationKey)));
        } else configurationTitle.style(style -> style.tooltips(new Component[0]));
        settings.bind(snapshot, category);
        if (category != null) {
            categoryTitle.setValue(Component.translatable(category.translationKey));
            if (categoryScroll instanceof PlatformCategorySettingsPanel panel) panel.bind(snapshot);
        }
        updateConnection();
    }

    private void configure(GunSnapshot active) {
        Item item = active.item().getItem();
        if (configuration == null || configuration.item != item) {
            configurationHost.clearAllChildren();
            configuration = new ConfiguredWeapon(item, WeaponConfigurationBindings.create(item, () -> selected));
            configurationHost.addChild(configuration.panel);
        }
        configuration.panel.bind(active);
        gunTargets.bind(active, snapshot.targetMask());
        var options = active.settings();
        enabled.setOn(options.enabled(), false);
        boolean medical = active.form() == GunForm.MEDICAL;
        supportSelfName.setDisplay(medical);
        supportTeamName.setDisplay(medical);
        supportSelf.setDisplay(medical);
        supportTeam.setDisplay(medical);
        if (medical) {
            supportSelf.setOn(options.supportSelf(), false);
            supportTeam.setOn(options.supportTeam(), false);
        }
    }

    private void updateConnection() {
        if (!expanded) {
            connection.setDisplay(false);
            return;
        }
        float rowTop = rows[selected].getPositionY() - canvas.getPositionY();
        float viewportTop = weapons.viewPort.getContentY() - canvas.getPositionY();
        float detailsTop = details.getPositionY() - canvas.getPositionY();
        float top = Math.max(viewportTop, rowTop);
        float bottom = Math.min(
                Math.min(viewportTop + weapons.viewPort.getContentHeight(), detailsTop + details.getSizeHeight()),
                rowTop + rows[selected].getSizeHeight());
        boolean visible = bottom > top;
        connection.setDisplay(visible);
        if (visible) connection.layout(style -> style.top(top).height(bottom - top));
    }

    private record ConfiguredWeapon(Item item, WeaponConfigurationPanel panel) {}
}
