package com.fish_dan_.data_energistics.client.screen.patternencoding;

import com.fish_dan_.data_energistics.api.entrypoint.client.PatternInfoEntry;
import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalTooltipLines;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Menu;
import com.lowdragmc.lowdraglib2.gui.util.TreeBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** Hosts the registered LDLib2 menu over the native AE screen. */
public final class PatternInfoMenu {

    private static final ObjectList<PatternInfoEntry> ENTRIES = new ObjectArrayList<>();

    private final Menu<PatternInfoEntry, PatternInfoEntry> menu;
    private final ModularUI ui;

    private PatternInfoMenu(Screen screen, Player player, Menu<PatternInfoEntry, PatternInfoEntry> menu) {
        this.menu = menu;
        var root = new UIElement().setAllowHitTest(false)
                .layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).widthPercent(100).heightPercent(100));
        root.addChild(menu);
        this.ui = new ModularUI(UI.of(root), player);
        ui.setScreenAndInit(screen);
    }

    public static void register(PatternInfoEntry entry) {
        ENTRIES.add(entry);
    }

    public static boolean hasEntries() {
        return !ENTRIES.isEmpty();
    }

    /** Creates a menu at the click position in its host's coordinates, if any plugin offers a choice. */
    public static @Nullable Menu<PatternInfoEntry, PatternInfoEntry> create(float x, float y, @Nullable ResourceLocation selectedType,
                                                                            @Nullable ResourceLocation selectedId, Consumer<PatternInfoEntry> selected) {
        if (ENTRIES.isEmpty()) return null;
        var tree = TreeBuilder.<PatternInfoEntry, PatternInfoEntry>start(null);
        for (var entry : ENTRIES) tree.leaf(entry, entry);

        var menu = new Menu<>(tree.build(), entry -> {
            var name = entry.name();
            if (entry.recipeType().equals(selectedType) && entry.recipeId().equals(selectedId))
                name = name.copy().withStyle(ChatFormatting.GREEN);
            var label = new Label().setText(name);
            if (entry.tooltip() != null) label.style(style -> style.tooltips(TerminalTooltipLines.split(entry.tooltip())));
            return label;
        });
        menu.setOnNodeClicked(node -> selected.accept(node.getContent()));
        menu.layout(layout -> layout.left(x).top(y));
        return menu;
    }

    public static @Nullable PatternInfoMenu open(Screen screen, Player player, float x, float y, @Nullable ResourceLocation selectedType,
                                                 @Nullable ResourceLocation selectedId, Consumer<PatternInfoEntry> selected) {
        var menu = create(x, y, selectedType, selectedId, selected);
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
        ui.onRemoved();
    }

    public void click(double x, double y, int button) {
        ui.refreshHoveredElementAtScreen((float) x, (float) y);
        ui.getWidget().mouseClicked(x, y, button);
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
}
