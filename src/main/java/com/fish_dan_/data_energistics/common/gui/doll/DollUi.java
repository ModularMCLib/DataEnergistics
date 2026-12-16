package com.fish_dan_.data_energistics.common.gui.doll;

import com.fish_dan_.data_energistics.api.gui.style.DEStylesheets;
import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.client.gui.doll.DollPreview;
import com.fish_dan_.data_energistics.client.gui.doll.skin.DollSkinPanel;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollActionPayload.Action;

import com.lowdragmc.lowdraglib2.gui.holder.IModularUIHolderMenu;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectImmutableList;

/** Real menu slots share the same LDLib2 tree and stylesheet on both logical sides. */
public final class DollUi {

    private final DollMenu menu;
    private final UIElement root = panel("doll-window");
    private final Label health = label("doll-health");
    private final Label state = label("doll-state");
    private final Label work = label("doll-work");
    private final UIElement behaviorOptions = panel("doll-behavior-options");
    private final Button behavior;
    private final Button wander;
    private final Button crank;
    private final Button activate;
    private final Button lock;

    private DollHost.View previous = DollHost.View.DEFAULT;

    private DollUi(DollMenu menu) {
        this.menu = menu;
        UIElement frame = panel("doll-frame");
        frame.setAllowHitTest(false);
        root.addChild(frame);

        UIElement equipment = panel("doll-equipment");
        UIElement cards = panel("doll-cards");
        UIElement skins = panel("doll-skins");
        UIElement controls = panel("doll-controls");
        UIElement actions = panel("doll-action-strip");
        controls.addChild(actions);
        var skinPanel = menu.isClientSide() ? new DollSkinPanel(menu, root, cards, skins, controls, actions) : null;
        equipment.addChild((skinPanel == null ? new UIElement() : new DollPreview(menu, skinPanel::getSelection)).addClass("doll-preview"));
        for (int index = 0; index < DollInventory.CARRIER; index++) equipment.addChild(slot(index));
        root.addChild(equipment);

        root.addChild(cards);

        UIElement status = panel("doll-status");
        behavior = button("doll-behavior", text("behavior_crank"), this::toggleBehaviorOptions);
        wander = button("doll-behavior-wander", text("behavior_wander"), () -> chooseBehavior(Action.WANDER));
        crank = button("doll-behavior-crank", text("behavior_crank"), () -> chooseBehavior(Action.WORK_AT_CRANK));
        behaviorOptions.addChildren(wander, crank);
        behaviorOptions.setVisible(false);
        behaviorOptions.setDisplay(false);
        status.addChildren(health, state, work, behavior, behaviorOptions);
        root.addChild(status);

        root.addChild(skins);

        activate = iconButton("doll-activate", () -> request(Action.ACTIVATION));
        lock = iconButton("doll-lock", () -> request(Action.LOCK));
        actions.addChildren(activate, lock);
        controls.addChild(slot(DollInventory.CARRIER));
        root.addChild(controls);

        // LDLib2 registers slots in tree order. The carrier completes the seven doll slots.
        var backpack = SharedBackpackStyles.createInventory();
        backpack.addClass("doll-backpack");
        root.addChild(backpack);
        refresh(previous);
        root.addEventListener(UIEvents.TICK, event -> {
            if (skinPanel == null) return;
            skinPanel.refresh();
            DollHost.View current = menu.getView();
            if (current.equals(previous)) return;
            previous = current;
            refresh(current);
        });
    }

    public static ModularUI mount(DollMenu menu) {
        DollUi screen = new DollUi(menu);
        ModularUI ui = ModularUI.of(UI.of(screen.root, ObjectImmutableList.of(
                DEStylesheets.DOLL.get(), DEStylesheets.SHARED_BACKPACK.get())), menu.getPlayer());
        ((IModularUIHolderMenu) (Object) menu).setModularUI(ui);
        if (menu.slots.size() != DollInventory.SIZE + 36 || menu.slots.get(DollInventory.CARRIER) != menu.getDollSlot(DollInventory.CARRIER)) {
            throw new IllegalStateException("Doll menu requires seven doll slots followed by the player inventory");
        }
        return ui;
    }

    private ItemSlot slot(int index) {
        ItemSlot slot = new ItemSlot(menu.getDollSlot(index));
        SharedBackpackStyles.standalone(slot);
        slot.addClass("doll-slot-" + index);
        return slot;
    }

    private void refresh(DollHost.View view) {
        health.setText(text("health", Math.round(view.health() * 10) / 10.0F, DollContents.MAX_HEALTH));
        state.setText(text(view.active() ? "active" : "inactive"));
        work.setText(text(switch (view.work()) {
            case IDLE -> "work_idle";
            case ROAMING -> "work_roaming";
            case CRANKING -> "work_cranking";
            case BLOCKED -> "work_blocked";
        }));
        behavior.setText(text(view.behavior() == Behavior.WANDER ? "behavior_wander" : "behavior_crank"));
        if (view.behavior() == Behavior.WANDER) {
            wander.addClass("doll-selected");
            crank.removeClass("doll-selected");
        } else {
            crank.addClass("doll-selected");
            wander.removeClass("doll-selected");
        }
        if (view.active()) activate.addClass("doll-active");
        else activate.removeClass("doll-active");
        activate.style(style -> style.tooltips(text(view.active() ? "deactivate" : "activate")));
        if (view.locked()) lock.addClass("doll-locked");
        else lock.removeClass("doll-locked");
        lock.style(style -> style.tooltips(text(view.locked() ? "unlock" : "lock")));
        lock.setActive(!view.active());
    }

    private void toggleBehaviorOptions() {
        boolean expanded = !behaviorOptions.isVisible();
        behaviorOptions.setVisible(expanded);
        behaviorOptions.setDisplay(expanded);
    }

    private void chooseBehavior(Action action) {
        toggleBehaviorOptions();
        request(action);
    }

    private void request(Action action) {
        if (menu.isClientSide()) menu.request(action, menu.getView().appearance());
    }

    public static Component text(String key, Object... arguments) {
        return Component.translatable("doll.data_energistics." + key, arguments);
    }

    private static UIElement panel(String style) {
        UIElement panel = new UIElement();
        panel.addClass(style);
        return panel;
    }

    private static Label label(String style) {
        Label label = new Label();
        label.addClass("doll-text").addClass(style);
        return label;
    }

    public static Button iconButton(String style, Runnable action) {
        Button button = button(style, Component.empty(), action).noText();
        UIElement icon = panel("doll-icon");
        icon.setAllowHitTest(false);
        button.addChild(icon);
        return button;
    }

    public static Button button(String style, String key, Runnable action) {
        return button(style, text(key), action);
    }

    public static Button button(String style, Component title, Runnable action) {
        Button button = new Button();
        button.addClass("doll-button").addClass(style);
        button.setText(title);
        button.setOnClick(event -> action.run());
        return button;
    }
}
