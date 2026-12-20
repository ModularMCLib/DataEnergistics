package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.api.gui.resource.DEUiResources.Sheet;
import com.fish_dan_.data_energistics.api.gui.style.SharedBackpackStyles;
import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;

import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEmitter;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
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
    static final int ERROR = 0xFFFF1900;
    static final int INPUT_TEXT = 0xFFEFEFEF;
    static final int INPUT_FONT_SIZE = 9;
    private static final TimeEmitterMode[] MODES = TimeEmitterMode.values();
    private static final int SIDEBAR_HOVER_OFFSET = 2;
    private static final int CONDITION_STATUS_X = 8 + TimeEmitterSettingsPanel.RIGHT_COLUMN_X;
    private static final SpriteTexture TICK_ICON = SpriteTexture.of("data_energistics:textures/guis/states/top_surface/tick.png");
    private static final SpriteTexture CLOCK_ICON = SpriteTexture.of("data_energistics:textures/guis/states/top_surface/clock.png");
    private static final IGuiTexture SUNRISE_ICON = SpriteTexture.of("data_energistics:textures/guis/states/top_surface/sunrise.png")
            .transform(0f, 1f);
    private final TimeEmitterMenu menu;
    private final UIElement root = new UIElement();
    private final TimeEmitterSettingsPanel[] panels = new TimeEmitterSettingsPanel[MODES.length];
    private final Label status = label(root, CONDITION_STATUS_X,
            TimeEmitterSettingsPanel.TOP + TimeEmitterSettingsPanel.INPUT_TOP_OFFSET,
            TimeEmitterSettingsPanel.FIELD_WIDTH, Component.empty());
    private final TimeEmitterClockPanel clocks;
    private final UIElement icon = at(new UIElement(), 1, 1, 16, 16);
    private final RPCEmitter apply;
    private TimeEmitterMode selected = TimeEmitterMode.TICKS;
    private @Nullable TimeEmitterConfig received;
    private @Nullable TimeEmitterConfig submitted;
    private int previousCountdown = -1;
    private String previousStatus = "";
    private int clientOffset;

    public static ModularUI create(TimeEmitterMenu menu, Player player) {
        var ui = new TimeEmitterUi(menu, player);
        ui.root.addChild(at(SharedBackpackStyles.createInventory(), 7, 117, 162, 76));
        return ModularUI.of(UI.of(ui.root, ObjectList.of(Sheet.SHARED_BACKPACK.get())), player);
    }

    private TimeEmitterUi(TimeEmitterMenu menu, Player player) {
        this.menu = menu;
        root.layout(layout -> layout.width(176).height(202));
        root.setOverflowVisible(true);
        root.style(style -> style.backgroundTexture(SpriteTexture.of("data_energistics:textures/guis/background.png")
                .setBorder(2, 2, 2, 4)));
        label(root, 8, 5, 96, Component.translatable("item.data_energistics.time_emitter"));
        label(root, CONDITION_STATUS_X, TimeEmitterSettingsPanel.TOP, TimeEmitterSettingsPanel.FIELD_WIDTH,
                text("condition_status"));
        status.layout(layout -> layout.height(TimeEmitterSettingsPanel.INPUT_HEIGHT).paddingAll(2).paddingBottom(1));
        status.style(style -> style.backgroundTexture(inputBackground()));
        status.textStyle(style -> style.fontSize(INPUT_FONT_SIZE - 0.25f).textColor(INPUT_TEXT).textShadow(true)
                .textAlignVertical(Vertical.CENTER));
        label(root, 8, 106, 162, Component.translatable("container.inventory"));
        clocks = new TimeEmitterClockPanel(root, menu);
        apply = root.addRPCEvent(RPCEventBuilder.simple(CompoundTag.class, data -> menu.apply(player, data)));
        addSidebar();
        for (var mode : MODES) {
            panels[mode.ordinal()] = new TimeEmitterSettingsPanel(root, mode, this::save);
        }
        select(selected);
        root.addEventListener(UIEvents.TICK, event -> {
            var config = menu.received();
            if (config != null && menu.status().wallMillis() != 0) refresh(config);
        });
    }

    private void addSidebar() {
        // AE2 common.json anchors VerticalButtonBar at (3, 1). Its single 16px icon
        // has an 18x20 frame and the rail overlaps the window edge by two pixels.
        var rail = at(new UIElement(), -19, 0, 21, 28);
        rail.style(style -> style.backgroundTexture(SpriteTexture.of("ae2:textures/gui/sprites/vertical_buttons_bg.png")
                .setBorder(0, 2, 0, 4)));
        root.addChild(rail);
        var toggle = at(new Button(), 3, 3, 18, 20);
        toggle.layout(layout -> layout.paddingAll(0));
        toggle.noText();
        var activeFrame = toolbarFrame(212, SIDEBAR_HOVER_OFFSET);
        toggle.buttonStyle(style -> style.baseTexture(toolbarFrame(176, 0))
                .hoverTexture(activeFrame).pressedTexture(activeFrame));
        rail.addChild(toggle);
        icon.setAllowHitTest(false);
        toggle.addChild(icon);
        toggle.addEventListener(UIEvents.MOUSE_ENTER, event -> icon.layout(layout -> layout.top(1 + SIDEBAR_HOVER_OFFSET)));
        toggle.addEventListener(UIEvents.MOUSE_LEAVE, event -> icon.layout(layout -> layout.top(1)));
        tip(toggle, () -> text("cycle_mode", modeName(selected), modeName(nextMode())));
        toggle.setOnClick(event -> switchMode(nextMode()));
    }

    private static IGuiTexture toolbarFrame(int x, float yOffset) {
        return SpriteTexture.of("ae2:textures/guis/states.png").setSprite(x, 128, 18, 20).transform(0f, yOffset);
    }

    private TimeEmitterMode nextMode() {
        return switch (selected) {
            case TICKS -> TimeEmitterMode.GAME;
            case GAME -> TimeEmitterMode.REAL;
            case REAL -> TimeEmitterMode.TICKS;
        };
    }

    private static Component modeName(TimeEmitterMode mode) {
        return text(switch (mode) {
            case TICKS -> "ticks";
            case GAME -> "game";
            case REAL -> "real";
        });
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
        icon.style(style -> style.backgroundTexture(switch (mode) {
            case TICKS -> TICK_ICON;
            case GAME -> CLOCK_ICON;
            case REAL -> SUNRISE_ICON;
        }));
        for (var entry : MODES) panels[entry.ordinal()].show(entry == mode);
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
            received = config;
            boolean acknowledged = config.equals(submitted);
            if (acknowledged) submitted = null;
            if (zoneChanged || !acknowledged && submitted == null) {
                clientOffset = clocks.clientOffset();
                var current = submitted == null ? config : submitted;
                panels[0].load(current.ticks(), clientOffset);
                panels[1].load(current.game(), clientOffset);
                panels[2].load(current.real(), clientOffset);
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
        status.textStyle(style -> style.textColor(error.isEmpty() ? INPUT_TEXT : ERROR));
    }

    static Component text(String key, Object... args) {
        return Component.translatable("gui.data_energistics.time_emitter." + key, args);
    }

    static <T extends UIElement> T at(T element, int x, int y, int width, int height) {
        element.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
        return element;
    }

    static SpriteTexture inputBackground() {
        return SpriteTexture.of("ae2:textures/guis/text_field.png")
                .setSprite(0, 0, 128, TimeEmitterSettingsPanel.INPUT_HEIGHT).setBorder(1, 0, 1, 0);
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
}
