package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.api.gui.style.DEStylesheets;
import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;

import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@NullMarked
public final class TimeEmitterUi {

    static final int INK = 0xFF404054;
    static final int ERROR = 0xFF992827;
    private static final TimeEmitterMode[] MODES = TimeEmitterMode.values();
    private final TimeEmitterMenu menu;
    private final UIElement root = new UIElement();
    private final Button[] tabs = new Button[MODES.length];
    private final TimeEmitterSettingsPanel[] panels = new TimeEmitterSettingsPanel[MODES.length];
    private final Label status = label(root, 8, 122, 117, Component.empty());
    private final Button confirm = button(root, 126, 120, 42, text("apply"), "action");
    private final TimeEmitterClockPanel clocks;
    private TimeEmitterMode selected = TimeEmitterMode.TICKS;
    private @Nullable TimeEmitterConfig loaded;
    private int previousCountdown = -1;
    private String previousStatus = "";

    public static ModularUI create(TimeEmitterMenu menu, Player player) {
        var ui = new TimeEmitterUi(menu, player);
        ui.root.addChild(at(SharedBackpackStyles.createInventory(), 7, 151, 162, 76));
        return ModularUI.of(UI.of(ui.root, ObjectList.of(DEStylesheets.SHARED_BACKPACK.get())), player);
    }

    private TimeEmitterUi(TimeEmitterMenu menu, Player player) {
        this.menu = menu;
        root.layout(layout -> layout.width(176).height(236));
        root.setOverflowVisible(true);
        root.style(style -> style.backgroundTexture(SpriteTexture.of("data_energistics:textures/guis/background.png")));
        label(root, 8, 5, 162, Component.translatable("item.data_energistics.time_emitter"));
        label(root, 8, 140, 162, Component.translatable("container.inventory"));
        clocks = new TimeEmitterClockPanel(root, menu);
        for (var mode : MODES) {
            int i = mode.ordinal();
            var tab = button(root, -20, 6 + 22 * i, 20, Component.empty(), "toolbar");
            tab.layout(layout -> layout.height(20));
            tab.noText();
            var icon = new ItemStackTexture(switch (mode) {
                case TICKS -> Items.REPEATER.getDefaultInstance();
                case GAME -> Items.DAYLIGHT_DETECTOR.getDefaultInstance();
                case REAL -> Items.CLOCK.getDefaultInstance();
            });
            var image = at(new UIElement(), 2, 2, 16, 16);
            image.setAllowHitTest(false);
            image.style(style -> style.backgroundTexture(icon));
            tab.addChild(image);
            tip(tab, () -> text(mode.name().toLowerCase(Locale.ROOT)));
            tab.setOnClick(event -> select(mode));
            tabs[i] = tab;
            panels[i] = new TimeEmitterSettingsPanel(root, mode, this::refreshStatus);
        }
        var apply = root.addRPCEvent(RPCEventBuilder.simple(CompoundTag.class, data -> menu.apply(player, data)));
        confirm.setOnClick(event -> {
            if (player.level().isClientSide() && confirm.isActive()) {
                apply.send(TimeEmitterMenu.encode(new TimeEmitterConfig(selected, panels[0].settings(), panels[1].settings(), panels[2].settings())));
            }
        });
        confirm.setActive(false);
        select(selected);
        root.addEventListener(UIEvents.TICK, event -> {
            var config = menu.received();
            if (config != null) refresh(config);
        });
    }

    private void select(TimeEmitterMode selected) {
        this.selected = selected;
        for (var mode : MODES) {
            boolean active = mode == selected;
            panels[mode.ordinal()].show(active);
            tabs[mode.ordinal()].buttonStyle(style -> style.baseTexture(surface("toolbar", active ? "selected" : "normal")));
        }
        refreshStatus();
    }

    private void refresh(TimeEmitterConfig config) {
        if (!config.equals(loaded)) {
            panels[0].load(config.ticks());
            panels[1].load(config.game());
            panels[2].load(config.real());
            loaded = config;
            select(config.mode());
        }
        clocks.tick();
        refreshStatus();
    }

    private void refreshStatus() {
        String error = panels[selected.ordinal()].error();
        boolean valid = error.isEmpty() && loaded != null;
        boolean validityChanged = confirm.isActive() != valid;
        if (validityChanged) confirm.setActive(valid);
        int ticks = clocks.countdown();
        String key = !error.isEmpty() ? error : !menu.status().online() ? "offline" : !menu.status().configured() ? "unconfigured" :
                menu.status().emitting() ? "emitting" : ticks > 0 ? "next" : "waiting";
        if (!validityChanged && previousStatus.equals(key) && previousCountdown == ticks) return;
        previousStatus = key;
        previousCountdown = ticks;
        status.setText(text(key, ticks));
        status.textStyle(style -> style.textColor(!error.isEmpty() || menu.status().emitting() ? ERROR :
                menu.status().online() && menu.status().configured() && ticks > 0 ? 0xFF236036 : INK));
        if (validityChanged) confirm.buttonStyle(style -> style.baseTexture(surface("action", valid ? "normal" : "disabled")));
    }

    static Component text(String key, Object... args) {
        return Component.translatable("gui.data_energistics.time_emitter." + key, args);
    }

    static <T extends UIElement> T at(T element, int x, int y, int width, int height) {
        element.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
        return element;
    }

    static Label label(UIElement root, int x, int y, int width, Component text) {
        var label = at(new Label(), x, y, width, 10);
        label.setText(text);
        label.textStyle(style -> style.fontSize(8).textColor(INK).textShadow(false).adaptiveWidth(false)
                .adaptiveHeight(false).textWrap(TextWrap.HOVER_ROLL));
        root.addChild(label);
        return label;
    }

    static void tip(UIElement element, Supplier<Component> tooltip) {
        element.setAllowHitTest(true);
        element.addEventListener(UIEvents.HOVER_TOOLTIPS, event -> event.hoverTooltips = new HoverTooltips(List.of(tooltip.get()), null, null, null));
    }

    private static SpriteTexture surface(String type, String state) {
        return SpriteTexture.of("data_energistics:textures/guis/states/top_surface/button/" + type + "/" + state + ".png");
    }

    static Button button(UIElement root, int x, int y, int width, Component text, String type) {
        var button = at(new Button(), x, y, width, 13);
        button.layout(layout -> layout.paddingAll(0));
        button.setText(text);
        button.textStyle(style -> style.fontSize(7).textColor(0xFFFFFFFF).textShadow(false));
        button.buttonStyle(style -> style.baseTexture(surface(type, "normal"))
                .hoverTexture(surface(type, "hovered")).pressedTexture(surface(type, "pressed")));
        root.addChild(button);
        return button;
    }
}
