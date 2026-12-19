package com.fish_dan_.data_energistics.client.hud.weapon_platform.information;

import com.fish_dan_.data_energistics.client.gui.GenericStackDisplayHelper;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.preferences.TacticalHudPreferences;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle;
import com.fish_dan_.data_energistics.config.client.hud.tactical.TacticalHudWidget;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.util.DrawerHelper;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.joml.Vector2f;

/** A single reusable information component, either freely placed or inserted into a sidebar. */
public final class TacticalInformationWidget extends UIElement {

    public static final int HEIGHT = 18;
    private static final ObjectList<Vector2f> CLOCK = clockOutline();

    @RequiredArgsConstructor
    public enum Content {

        REAL_TIME(TacticalHudWidget.REAL_TIME, 64),
        GAME_TIME(TacticalHudWidget.GAME_TIME, 64),
        SESSION_TIME(TacticalHudWidget.SESSION_TIME, 82),
        CONNECTION(TacticalHudWidget.CONNECTION, 220),
        ENERGY(TacticalHudWidget.ENERGY, 240),
        FLOW(TacticalHudWidget.FLOW, 240),
        COORDINATES(TacticalHudWidget.COORDINATES, 184);

        public static final ObjectList<Content> ALL = ObjectList.of(values());
        public final TacticalHudWidget widget;
        private final int width;
    }

    private final Content content;
    @Getter
    private final TacticalHudWidget widget;
    private final Label label = new Label();
    private final boolean compact;

    public TacticalInformationWidget(Content content) {
        this.content = content;
        widget = content.widget;
        compact = widget.fixedToHeader();
        label.addClasses("platform-hud-label", "platform-hud-information-label");
        label.setAllowHitTest(false);
        style(style -> style.tooltips(Component.translatable(widget.translationKey())));
        addChild(label);
    }

    public int freeWidth() {
        return content.width;
    }

    public void configure(int width, int height) {
        WeaponPlatformStyle.place(label, 14, compact ? 0 : 2, width - 18, compact ? height : height - 4);
    }

    public int contentWidth(Font font) {
        return 18 + (int) Math.ceil(font.width(label.getValue()) * 8f / font.lineHeight);
    }

    public void refresh(PlatformSnapshot snapshot, Vec3 position, long dayTime, boolean docked) {
        var style = TacticalHudPreferences.get(widget);
        label.textStyle(value -> value.textColor(style.textColor()).textShadow(true));
        Component value = switch (content) {
            case REAL_TIME -> Component.literal(TacticalHudClock.realTime());
            case GAME_TIME -> Component.literal(TacticalHudClock.gameTime(dayTime));
            case SESSION_TIME -> Component.literal(TacticalHudClock.playtime());
            case COORDINATES -> Component.literal("X ").append(Integer.toString((int) Math.floor(position.x)))
                    .append(docked ? "\nY " : "  Y ").append(Integer.toString((int) Math.floor(position.y)))
                    .append("  Z ").append(Integer.toString((int) Math.floor(position.z)));
            case CONNECTION -> {
                var connection = Component
                        .translatable(snapshot.failed() ? "gui.data_energistics.weapon_platform.network_short.error" :
                                snapshot.connected() ? "gui.data_energistics.weapon_platform.network_short.connected" :
                                        "gui.data_energistics.weapon_platform.network_short.disconnected");
                if (snapshot.connected()) connection.append(docked ? "\n" : " · ").append(Component
                        .translatable("hud.data_energistics.weapon_platform.quantum_link", snapshot.network().frequency()));
                yield connection;
            }
            case ENERGY -> snapshot.connected() ? Component.translatable(
                    docked ? "hud.data_energistics.weapon_platform.energy_compact" :
                            "hud.data_energistics.weapon_platform.energy",
                    amount(snapshot.network().stored()), amount(snapshot.network().capacity())) : unavailable();
            case FLOW -> snapshot.connected() ? Component.translatable(
                    docked ? "hud.data_energistics.weapon_platform.energy_flow_stacked" :
                            "hud.data_energistics.weapon_platform.energy_flow",
                    amount(snapshot.network().input()), amount(snapshot.network().usage())) : unavailable();
        };
        if (!value.equals(label.getValue())) label.setValue(value);
    }

    private Component unavailable() {
        return Component.translatable(widget.translationKey()).append(" —");
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        var style = TacticalHudPreferences.get(widget);
        int color = style.textColor(), line = style.lineColor();
        int x = Math.round(getPositionX()) + 2, y = Math.round(getPositionY()) + (compact ? 1 : 3);
        var graphics = context.graphics;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        switch (content) {
            case REAL_TIME, GAME_TIME, SESSION_TIME -> {
                DrawerHelper.drawLines(graphics, CLOCK, color, color, 1);
                graphics.fill(4, 2, 5, 5, color);
                graphics.fill(4, 4, 7, 5, color);
                if (widget == TacticalHudWidget.SESSION_TIME) graphics.fill(3, -2, 6, -1, color);
                if (widget == TacticalHudWidget.REAL_TIME) graphics.fill(1, 8, 8, 9, color);
            }
            case CONNECTION -> {
                graphics.renderOutline(0, 2, 4, 4, color);
                graphics.renderOutline(5, 2, 4, 4, color);
                graphics.fill(3, 3, 6, 5, color);
            }
            case ENERGY -> {
                graphics.renderOutline(0, 1, 8, 7, color);
                graphics.fill(8, 3, 9, 6, color);
                graphics.fill(2, 3, 6, 6, color);
            }
            case FLOW -> {
                graphics.fill(0, 1, 7, 2, color);
                graphics.fill(6, 0, 8, 4, color);
                graphics.fill(2, 6, 9, 7, color);
                graphics.fill(1, 4, 3, 8, color);
            }
            case COORDINATES -> {
                graphics.fill(4, 0, 5, 9, color);
                graphics.fill(0, 4, 9, 5, color);
                graphics.renderOutline(2, 2, 5, 5, color);
            }
        }
        graphics.pose().popPose();
        if (!compact && style.lineWidth() > 0)
            graphics.fill(Math.round(getPositionX()), Math.round(getPositionY() + getSizeHeight() - style.lineWidth()),
                    Math.round(getPositionX() + getSizeWidth()), Math.round(getPositionY() + getSizeHeight()), line);
    }

    private static String amount(double value) {
        return GenericStackDisplayHelper.formatCompactAmount((long) value);
    }

    private static ObjectList<Vector2f> clockOutline() {
        ObjectList<Vector2f> points = new ObjectArrayList<>(17);
        for (int index = 0; index <= 16; index++) {
            double angle = Math.PI * 2 * index / 16;
            points.add(new Vector2f(4 + (float) Math.cos(angle) * 4, 4 + (float) Math.sin(angle) * 4));
        }
        return points;
    }
}
