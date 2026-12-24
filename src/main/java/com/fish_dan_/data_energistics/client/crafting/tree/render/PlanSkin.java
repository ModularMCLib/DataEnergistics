package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.Data_Energistics;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.texture.TransformTexture;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.WeakHashMap;

/** Shared DE terminal/doll material treatment for the plan screen; existing textures, not redrawn buttons. */
public final class PlanSkin {

    // DE player_terminal.lss / doll.lss: physical shell, raised lip and recessed rail.
    public static final int PANEL = 0xFFCBCCD4, OUTLINE = 0xFF413F54, RIM = 0xFFF2F2F2;
    public static final int LIGHT = 0xFFE3E3EA, RAIL = 0xFF9A9FB4, RAISED = 0xFFADB0C4;
    public static final int SHADOW = 0xFF696D88, LOW = 0xFF878FA5, DISABLED_TEXT = 0xFFE6E7F0;
    public static final int SELECTED_RIM = 0xFFDAFFFF;
    // Use the existing bright Trinity background inside the actual recessed DE well.
    // A fully dark terminal rail obscures the reference algorithm's origin-color lines.
    public static final int CANVAS = LIGHT;
    public static final int TABLE_ROW = LIGHT, TABLE_ALT = 0xFFD7D8E1;
    public static final Plate LABEL_PLATE = new Plate(
            Data_Energistics.id("textures/guis/states/top_surface/slot/group/standalone.png"), 23, 30, 2, 4, .5F);
    private static final String BUTTON = "states/top_surface/button/";

    /** The doll gallery card's sprite and slice dimensions, scaled to fit a graph label. */
    public record Plate(ResourceLocation texture, int width, int height, int rim, int bottom, float scale) {

        SpriteTexture sprite() {
            return SpriteTexture.of(texture).setSprite(0, 0, width, height).setBorder(rim, rim, rim, bottom);
        }
    }

    public enum Family {
        TOOLBAR,
        DIALOG,
        CPU,
        MENU
    }

    private record State(Family family, boolean active, boolean selected) {}

    private static final Map<Button, State> states = new WeakHashMap<>(); // Only live buttons, not plans/graphs.

    private PlanSkin() {}

    public static SpriteTexture sprite(String resource) {
        return SpriteTexture.of(Data_Energistics.id("textures/guis/" + resource + ".png"));
    }

    public static SpriteTexture panel() {
        return sprite("digital_panel").setSprite(0, 0, 256, 256).setBorder(2, 2, 2, 4);
    }

    public static SpriteTexture entry() {
        return sprite("backpack/middle");
    }

    public static SpriteTexture field(boolean focused) {
        return sprite("states/top_surface/" + (focused ? "text_box" : "text_box_0")).setSprite(0, 0, 110, 16).setBorder(1);
    }

    public static SpriteTexture thumb(boolean horizontal, boolean active) {
        return sprite("states/small_top_surface/" + (horizontal ? "horizontal_slider_" : "small_slider_") + (active ? "0" : "2")).setBorder(2);
    }

    public static IGuiTexture inset(int center) {
        return new WellTexture(center);
    }

    public static SpriteTexture buttonTexture(Family family, String state) {
        if (family == Family.MENU) {
            if ("normal".equals(state)) return sprite("trinity_data_core/cpu_entry").setBorder(1);
            if ("hovered".equals(state)) return sprite("trinity_data_core/cpu_entry_selected").setBorder(1);
        }
        String path = switch (family) {
            case TOOLBAR -> "toolbar/" + state;
            case CPU, MENU -> "list_entry/" + state;
            case DIALOG -> "pressed".equals(state) ? "dialog_action/disabled" : "dialog_action/" + state;
        };
        return sprite(BUTTON + path).setBorder(2);
    }

    /** Native Button draws baseTexture when inactive; install the genuine disabled sprite explicitly. */
    public static void applyButton(Button button, Family family, boolean selected) {
        State state = new State(family, button.isActive(), selected);
        State old = states.get(button);
        if (state.equals(old)) return;
        states.put(button, state);
        if (old == null) {
            // The native pressed asset is dark; keep text legible while actually held.
            button.addEventListener(UIEvents.MOUSE_DOWN, e -> { if (e.button == 0 && button.isActive()) button.textStyle(s -> s.textColor(family == Family.CPU || family == Family.MENU ? GraphColors.TEXT : RIM)); });
            button.addEventListener(UIEvents.MOUSE_UP, e -> restoreText(button));
            button.addEventListener(UIEvents.MOUSE_LEAVE, e -> restoreText(button));
        }
        String base = !state.active() ? "disabled" : selected && family == Family.TOOLBAR ? "selected" : "normal";
        button.buttonStyle(s -> s.baseTexture(buttonTexture(family, base))
                .hoverTexture(buttonTexture(family, state.active() ? "hovered" : "disabled"))
                .pressedTexture(buttonTexture(family, state.active() ? "pressed" : "disabled")));
        boolean menu = family == Family.MENU;
        button.textStyle(s -> s.fontSize(menu ? 8 : 7).textShadow(false).textColor(state.active() ? GraphColors.TEXT : DISABLED_TEXT)
                .adaptiveWidth(!menu)
                .textAlignHorizontal(menu ? Horizontal.LEFT : Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
    }

    private static void restoreText(Button b) {
        b.textStyle(s -> s.textColor(b.isActive() ? GraphColors.TEXT : DISABLED_TEXT));
    }

    private static final class WellTexture extends TransformTexture {

        private final int center;
        private final SpriteTexture frame = sprite("states/top_surface/text_box_0").setSprite(0, 0, 110, 16).setBorder(1, 3, 1, 1);

        private WellTexture(int center) {
            this.center = center;
        }

        @Override
        protected void drawInternal(GuiGraphics g, float mx, float my, float x, float y, float w, float h, float dt) {
            frame.draw(g, mx, my, x, y, w, h, dt);
            // Reuse the actual text-box nine-slice's native upper shadow and light rim. Fill only the center
            // with the project's own Trinity canvas tone so origin-colored wires stay legible.
            if (w > 2 && h > 4) {
                g.pose().pushPose();
                g.pose().translate(x + 1, y + 3, 0);
                g.pose().scale(w - 2, h - 4, 1);
                g.fill(0, 0, 1, 1, center);
                g.pose().popPose();
            }
        }

        @Override
        public IGuiTexture copy() {
            var copy = new WellTexture(center);
            copy.copyTransform(this);
            return copy;
        }

        @Override
        public IGuiTexture setColor(int color) {
            return copy();
        }
    }
}
