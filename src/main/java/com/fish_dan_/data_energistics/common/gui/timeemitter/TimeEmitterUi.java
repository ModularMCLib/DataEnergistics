package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.api.gui.style.DEStylesheets;
import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;

import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEmitter;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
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

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

@NullMarked
public final class TimeEmitterUi {

    static final int INK = 0xFF404054;
    static final int ERROR = 0xFF992827;
    private static final TimeEmitterMode[] MODES = TimeEmitterMode.values();
    private final TimeEmitterMenu menu;
    private final UIElement root = new UIElement();
    private final TimeEmitterSettingsPanel[] panels = new TimeEmitterSettingsPanel[MODES.length];
    private final Label status = label(root, 8, 121, 162, Component.empty());
    private final TimeEmitterClockPanel clocks;
    private final Button format = control(140, 3, 28, 12, Component.literal("24h"));
    private final Button half = control(108, 3, 30, 12, Component.empty());
    private boolean twelve;
    private final Button ticks = control(8, 38, 80, 14, text("ticks"));
    private final Button game = control(88, 38, 80, 14, text("game"));
    private final Label real = label(root, 8, 41, 160, text("real"));
    private final UIElement underline = at(new UIElement(), 8, 51, 80, 2);
    private final UIElement icon = at(new UIElement(), 3, 4, 13, 13);
    private final RPCEmitter apply;
    private TimeEmitterMode selected = TimeEmitterMode.TICKS;
    private TimeEmitterMode gameMode = TimeEmitterMode.TICKS;
    private @Nullable TimeEmitterConfig received;
    private @Nullable TimeEmitterConfig submitted;
    private int previousCountdown = -1;
    private String previousStatus = "";
    private int clientOffset;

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
        label(root, 8, 5, 96, Component.translatable("item.data_energistics.time_emitter"));
        label(root, 8, 140, 162, Component.translatable("container.inventory"));
        clocks = new TimeEmitterClockPanel(root, menu);
        apply = root.addRPCEvent(RPCEventBuilder.simple(CompoundTag.class, data -> menu.apply(player, data)));
        addSidebar();
        var baseline = at(new UIElement(), 8, 52, 160, 1);
        baseline.style(style -> style.backgroundTexture(new ColorRectTexture(0xFF9A9FB4)));
        underline.style(style -> style.backgroundTexture(new ColorRectTexture(0xFF32679A)));
        baseline.setAllowHitTest(false);
        underline.setAllowHitTest(false);
        root.addChildren(baseline, underline);
        for (var tab : new Button[] { ticks, game }) {
            tab.buttonStyle(style -> style.baseTexture(IGuiTexture.EMPTY));
            tab.layout(layout -> layout.paddingBottom(1));
        }
        format.setOnClick(event -> {
            if (received != null && panels[selected.ordinal()].error().isEmpty()) setTwelve(!twelve);
        });
        tip(format, () -> text("format_help"));
        half.setOnClick(event -> {
            var panel = panels[selected.ordinal()];
            panel.cycleHalf();
            updateHalf();
            if (panel.error().isEmpty()) save();
        });
        tip(half, () -> text("half_help"));
        ticks.setOnClick(event -> switchMode(TimeEmitterMode.TICKS));
        game.setOnClick(event -> switchMode(TimeEmitterMode.GAME));
        for (var mode : MODES) {
            panels[mode.ordinal()] = new TimeEmitterSettingsPanel(root, mode, this::save);
        }
        select(selected);
        root.addEventListener(UIEvents.TICK, event -> {
            var config = menu.received();
            if (config != null && menu.status().wallMillis() != 0) refresh(config);
        });
    }

    private void setTwelve(boolean enabled) {
        twelve = enabled;
        clocks.setTwelve(enabled);
        format.setText(Component.literal(enabled ? "12h" : "24h"));
        for (var panel : panels) panel.setTwelve(enabled);
        updateHalf();
    }

    private void updateHalf() {
        half.setDisplay(twelve);
        half.setText(text(switch (panels[selected.ordinal()].notation()) {
            case AM -> "am";
            case PM -> "pm";
            case BOTH -> "both";
        }));
    }

    private void addSidebar() {
        var toggle = control(-18, 15, 19, 21, Component.empty());
        toggle.noText();
        toggle.buttonStyle(style -> style.baseTexture(new ColorRectTexture(INK))
                .hoverTexture(new ColorRectTexture(0xFF526589))
                .pressedTexture(new ColorRectTexture(0xFF2B344C)));
        icon.setAllowHitTest(false);
        toggle.addChild(icon);
        tip(toggle, () -> text(selected == TimeEmitterMode.REAL ? "to_game" : "to_real"));
        toggle.setOnClick(event -> switchMode(selected == TimeEmitterMode.REAL ? gameMode : TimeEmitterMode.REAL));
    }

    private void switchMode(TimeEmitterMode mode) {
        if (received == null || mode == selected) return;
        var active = panels[selected.ordinal()];
        if (!active.error().isEmpty()) active.load((submitted == null ? received : submitted).selected(), clientOffset);
        select(mode);
        save();
    }

    private void select(TimeEmitterMode mode) {
        selected = mode;
        boolean inGame = mode != TimeEmitterMode.REAL;
        if (inGame) gameMode = mode;
        ticks.setDisplay(inGame);
        game.setDisplay(inGame);
        real.setDisplay(!inGame);
        boolean tickMode = mode == TimeEmitterMode.TICKS;
        ticks.textStyle(style -> style.textColor(tickMode ? 0xFF214D7B : INK));
        game.textStyle(style -> style.textColor(tickMode ? INK : 0xFF214D7B));
        underline.setDisplay(inGame);
        underline.layout(layout -> layout.left(tickMode ? 8 : 88));
        icon.style(style -> style.backgroundTexture(inGame ? TimeSourceIcon.SUNRISE : TimeSourceIcon.CLOCK));
        for (var entry : MODES) panels[entry.ordinal()].show(entry == mode);
        updateHalf();
    }

    private void save() {
        if (received == null) return;
        var config = new TimeEmitterConfig(selected, panels[0].serverSettings(), panels[1].serverSettings(), panels[2].serverSettings());
        if (config.equals(submitted) || submitted == null && menu.status().configured() && config.equals(received)) return;
        submitted = config.equals(received) ? null : config;
        apply.send(TimeEmitterMenu.encode(config));
    }

    private void refresh(TimeEmitterConfig config) {
        clocks.tick();
        boolean zoneChanged = clientOffset != clocks.clientOffset();
        if ((config != received || zoneChanged) && (received == null || !panels[selected.ordinal()].editing())) {
            boolean initial = received == null;
            received = config;
            boolean acknowledged = config.equals(submitted);
            if (acknowledged) submitted = null;
            if (zoneChanged || !acknowledged && submitted == null) {
                clientOffset = clocks.clientOffset();
                var current = submitted == null ? config : submitted;
                panels[0].load(current.ticks(), clientOffset);
                panels[1].load(current.game(), clientOffset);
                panels[2].load(current.real(), clientOffset);
                if (initial && current.selected().twice()) setTwelve(true);
                select(current.mode());
            }
        }
        refreshStatus();
    }

    private void refreshStatus() {
        String error = panels[selected.ordinal()].error();
        int ticks = clocks.countdown();
        String key = !error.isEmpty() ? error : !menu.status().online() ? "offline" : !menu.status().configured() ? "unconfigured" :
                menu.status().emitting() ? "emitting" : ticks > 0 ? "next" : "waiting";
        if (previousStatus.equals(key) && previousCountdown == ticks) return;
        previousStatus = key;
        previousCountdown = ticks;
        status.setText(text(key, ticks));
        status.textStyle(style -> style.textColor(!error.isEmpty() || menu.status().emitting() ? ERROR :
                menu.status().online() && menu.status().configured() && ticks > 0 ? 0xFF236036 : INK));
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

    private Button control(int x, int y, int width, int height, Component text) {
        var button = at(new Button(), x, y, width, height);
        button.layout(layout -> layout.paddingAll(0));
        button.setText(text);
        button.textStyle(style -> style.fontSize(8).textColor(INK).textShadow(false));
        button.buttonStyle(style -> style.baseTexture(new ColorRectTexture(0xFFE3E5EF))
                .hoverTexture(new ColorRectTexture(0xFFEDF4FF))
                .pressedTexture(new ColorRectTexture(0xFFB3CBE4)));
        root.addChild(button);
        return button;
    }
}
