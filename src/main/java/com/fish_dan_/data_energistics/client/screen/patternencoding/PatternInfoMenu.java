package com.fish_dan_.data_energistics.client.screen.patternencoding;

import com.fish_dan_.data_energistics.api.entrypoint.client.PatternInfoEntry;
import com.fish_dan_.data_energistics.api.gui.resource.DEUiResources.Sheet;
import com.fish_dan_.data_energistics.client.gui.terminal.TerminalActionButton;
import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalTooltipLines;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** Hosts the registered LDLib2 menu over the native AE screen. */
public final class PatternInfoMenu {

    private static final ObjectList<PatternInfoEntry> ENTRIES = new ObjectArrayList<>();

    private final Choices menu;
    private final ModularUI ui;

    private PatternInfoMenu(Screen screen, Player player, Choices menu) {
        this.menu = menu;
        var root = new UIElement().setAllowHitTest(false)
                .layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).widthPercent(100).heightPercent(100));
        root.addChild(menu);
        this.ui = new ModularUI(UI.of(root, ObjectList.of(Sheet.PLAYER_TERMINAL.get())), player);
        ui.setScreenAndInit(screen);
    }

    public static void register(PatternInfoEntry entry) {
        ENTRIES.add(entry);
    }

    public static boolean hasEntries() {
        return !ENTRIES.isEmpty();
    }

    /** Creates a menu at the click position in its host's coordinates, if any plugin offers a choice. */
    public static @Nullable Choices create(float x, float y, int screenWidth, int screenHeight,
                                           @Nullable ResourceLocation selectedType, @Nullable ResourceLocation selectedId,
                                           Consumer<PatternInfoEntry> selected, Runnable closed) {
        return hasEntries() ? new Choices(x, y, screenWidth, screenHeight, selectedType, selectedId, selected, closed) : null;
    }

    public static @Nullable PatternInfoMenu open(Screen screen, Player player, float x, float y, @Nullable ResourceLocation selectedType,
                                                 @Nullable ResourceLocation selectedId, Consumer<PatternInfoEntry> selected) {
        var menu = create(x, y, screen.width, screen.height, selectedType, selectedId, selected, () -> {});
        return menu == null ? null : new PatternInfoMenu(screen, player, menu);
    }

    public Rect2i bounds() {
        return new Rect2i(Math.round(menu.getPositionX()), Math.round(menu.getPositionY()),
                Math.round(menu.getSizeWidth()), Math.round(menu.getSizeHeight()));
    }

    public boolean contains(double x, double y) {
        return menu.isIntersectWithPoint(x, y);
    }

    public boolean open() {
        return menu.getParent() != null;
    }

    public void close() {
        if (open()) menu.close();
        ui.onRemoved();
    }

    public void click(double x, double y, int button) {
        ui.refreshHoveredElementAtScreen((float) x, (float) y);
        ui.getWidget().mouseClicked(x, y, button);
    }

    public void scroll(double x, double y, double horizontal, double vertical) {
        ui.refreshHoveredElementAtScreen((float) x, (float) y);
        ui.getWidget().mouseScrolled(x, y, horizontal, vertical);
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 600);
            ui.getWidget().mouseMoved(mouseX, mouseY);
            ui.getWidget().render(graphics, mouseX, mouseY, partialTick);
        } finally {
            graphics.pose().popPose();
        }
    }

    /** Upload-style rows with one expandable mod group at a time. */
    public static final class Choices extends ScrollerView {

        private static final int ROW_HEIGHT = 14;
        private static final int ROW_FONT_SIZE = 7;
        private static final int MAX_VISIBLE_ROWS = 8;
        private static final int PADDING = 1;
        private static final int ROW_INSET = 4;
        private static final int CHILD_INSET = 12;

        private final Object2ObjectMap<String, ObjectList<PatternInfoEntry>> groups = new Object2ObjectLinkedOpenHashMap<>();
        private final float anchorY;
        private final int screenHeight;
        private final @Nullable ResourceLocation selectedType;
        private final @Nullable ResourceLocation selectedId;
        private final Consumer<PatternInfoEntry> select;
        private final Runnable closed;
        private @Nullable String expanded;

        private Choices(float x, float y, int screenWidth, int screenHeight, @Nullable ResourceLocation selectedType,
                        @Nullable ResourceLocation selectedId, Consumer<PatternInfoEntry> select, Runnable closed) {
            this.anchorY = y;
            this.screenHeight = screenHeight;
            this.selectedType = selectedType;
            this.selectedId = selectedId;
            this.select = select;
            this.closed = closed;
            for (var entry : ENTRIES)
                groups.computeIfAbsent(entry.recipeType().getNamespace(), ignored -> new ObjectArrayList<>()).add(entry);

            addClass("terminal-panel");
            style(style -> style.zIndex(20));
            int width = Math.min(preferredWidth(), screenWidth);
            layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(Math.clamp(x, 0, screenWidth - width))
                    .width(width).paddingAll(PADDING));
            scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL).verticalScrollDisplay(ScrollDisplay.NEVER)
                    .horizontalScrollDisplay(ScrollDisplay.NEVER).adaptiveHeight(false).adaptiveWidth(false)
                    .minScrollPixel(ROW_HEIGHT).maxScrollPixel(ROW_HEIGHT));
            viewPort.layout(layout -> layout.paddingAll(0));
            viewPort.style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
            viewContainer.layout(layout -> layout.widthPercent(100).flexDirection(FlexDirection.COLUMN));
            rebuild();
        }

        private int preferredWidth() {
            Font font = Minecraft.getInstance().font;
            int width = 0;
            for (var group : groups.object2ObjectEntrySet()) {
                var entries = group.getValue();
                String modId = group.getKey();
                if (entries.size() == 1) {
                    width = Math.max(width, rowWidth(font, singleName(modId, entries.getFirst()), ROW_INSET));
                    continue;
                }
                String display = modName(modId);
                width = Math.max(width, rowWidth(font, groupName(display, false), ROW_INSET));
                width = Math.max(width, rowWidth(font, groupName(display, true), ROW_INSET));
                for (var entry : entries) width = Math.max(width, rowWidth(font, entry.name(), CHILD_INSET));
            }
            return width + 2 * PADDING;
        }

        private static int rowWidth(Font font, Component name, int indent) {
            return indent + ROW_INSET + (int) Math.ceil(font.width(name) * (float) ROW_FONT_SIZE / font.lineHeight);
        }

        private void rebuild() {
            viewContainer.clearAllChildren();
            for (var group : groups.object2ObjectEntrySet()) {
                String modId = group.getKey();
                var entries = group.getValue();
                if (entries.size() == 1) {
                    var entry = entries.getFirst();
                    addRecipe(entry, singleName(modId, entry), ROW_INSET);
                    continue;
                }
                boolean open = modId.equals(expanded);
                var name = groupName(modName(modId), open);
                var hint = Component.translatable("gui.data_energistics.player_terminal.transfer_info." + (open ? "collapse" : "expand"));
                var header = row(name, ROW_INSET, !open && entries.stream().anyMatch(this::selected), ObjectList.of(Component.literal(modId), hint));
                header.setOnClick(event -> {
                    if (event.button != 1) return;
                    expanded = open ? null : modId;
                    rebuild();
                });
                viewContainer.addChild(header);
                if (open) for (var entry : entries) addRecipe(entry, entry.name(), CHILD_INSET);
            }
            int height = Math.min(screenHeight, Math.min(MAX_VISIBLE_ROWS, viewContainer.getChildren().size()) * ROW_HEIGHT + 2 * PADDING);
            layout(layout -> layout.top(Math.clamp(anchorY, 0, screenHeight - height)).height(height));
        }

        private static Component singleName(String modId, PatternInfoEntry entry) {
            return Component.translatable("gui.data_energistics.player_terminal.transfer_info.recipe_type", modId, entry.name());
        }

        private static String modName(String modId) {
            return ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getDisplayName()).orElse(modId);
        }

        private static Component groupName(String modName, boolean open) {
            return Component.literal((open ? "− " : "+ ") + modName);
        }

        private void addRecipe(PatternInfoEntry entry, Component name, int indent) {
            var tooltip = entry.tooltip() == null ? ObjectList.of(entry.name()) : ObjectList.of(entry.name(), entry.tooltip());
            var button = row(name, indent, selected(entry), tooltip);
            button.setOnClick(event -> {
                if (event.button != 0) return;
                select.accept(entry);
                close();
            });
            viewContainer.addChild(button);
        }

        private boolean selected(PatternInfoEntry entry) {
            return entry.recipeType().equals(selectedType) && entry.recipeId().equals(selectedId);
        }

        private static TerminalActionButton row(Component name, int indent, boolean selected, ObjectList<Component> tooltip) {
            var button = new TerminalActionButton();
            button.addClass("terminal-upload-button");
            button.addClass("terminal-upload-row");
            if (selected) button.addClass("selected");
            button.noText();
            button.layout(layout -> layout.widthPercent(100).height(ROW_HEIGHT).flexShrink(0));
            var label = new Label().setText(name);
            label.addClass("terminal-label");
            label.addClass("terminal-upload-name");
            label.textStyle(style -> style.fontSize(ROW_FONT_SIZE).textWrap(TextWrap.HOVER_ROLL));
            label.setAllowHitTest(false);
            label.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(indent).right(ROW_INSET).top(0).height(ROW_HEIGHT));
            button.addChild(label);
            button.style(style -> style.tooltips(TerminalTooltipLines.split(tooltip).toArray(Component[]::new)));
            return button;
        }

        public void close() {
            getParent().removeChild(this);
            closed.run();
        }
    }
}
