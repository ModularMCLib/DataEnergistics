package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalTooltipLines;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;

import dev.vfyjxf.taffy.style.TaffyPosition;
import org.jspecify.annotations.Nullable;

/** Runtime HUD defaults and dynamic geometry; the platform stylesheet owns the static theme. */
public final class WeaponPlatformStyle {

    public static final int TEXT = 0xff343548;
    public static final int EDGE = 0xfff2f2f2;
    /** Palette from states/top_surface/selection/text_field/selected.png, including its authored alpha. */
    public static final int HUD_INFORMATION_BACKGROUND = 0x6693ffde;
    public static final int HUD_INFORMATION_EDGE = 0xff57e0bb;

    private WeaponPlatformStyle() {}

    /** Ordered stylesheet parts of each non-interactive frame, from the back surface to the trim. */
    public enum Frame {

        ASSEMBLY("platform-assembly-edge",
                "platform-assembly-top", "platform-assembly-step", "platform-assembly-raised",
                "platform-assembly-right", "platform-assembly-bottom", "platform-assembly-left"),
        SUMMARY("platform-summary-edge", "platform-summary-top", "platform-summary-right", "platform-summary-bottom"),
        CONFIGURATION(null, "platform-connection-left", "platform-connection-top", "platform-connection-right"),
        CONNECTION(null, "platform-connection-top", "platform-connection-bottom"),
        WEAPON("platform-weapon-frame-part",
                "platform-weapon-frame-upper-surface", "platform-weapon-frame-lower-surface", "platform-weapon-frame-top",
                "platform-weapon-frame-right", "platform-weapon-frame-bottom", "platform-weapon-frame-left",
                "platform-weapon-frame-upper-shadow"),
        COVER("platform-weapon-frame-part",
                "platform-weapon-frame-cover-surface", "platform-weapon-frame-step", "platform-weapon-frame-lowered",
                "platform-weapon-frame-lower-shadow"),
        EFFECT(null, "platform-effect-group-vertical", "platform-effect-group-top", "platform-effect-group-bottom"),
        OPTION(null, "platform-group-vertical", "platform-group-top", "platform-group-bottom"),
        PERCENTAGE(null, "platform-percentage-rail-rim", "platform-percentage-rail-center", "platform-percentage-rail-shadow");

        private final @Nullable String shared;
        private final String[] parts;

        Frame(@Nullable String shared, String... parts) {
            this.shared = shared;
            this.parts = parts;
        }

        public void addTo(UIElement parent) {
            for (String part : parts) {
                UIElement edge = new UIElement();
                if (shared != null) edge.addClass(shared);
                edge.addClass(part);
                edge.setAllowHitTest(false);
                parent.addChild(edge);
            }
        }
    }

    /** LDLib expects individual tooltip lines. Measure the translated text once when creating the panel. */
    static void description(UIElement element, String key) {
        var lines = TerminalTooltipLines.wrap(260, Component.translatable(key));
        element.style(style -> style.tooltips(lines));
    }

    static void label(UIElement parent, Label label, Component text, String name) {
        label.setValue(text);
        label.setAllowHitTest(false);
        label.addClass("platform-label");
        label.addClass(name);
        parent.addChild(label);
    }

    public static void place(UIElement element, int x, int y, int width, int height) {
        element.layout(style -> style.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
    }
}
