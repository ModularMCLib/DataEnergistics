package com.fish_dan_.data_energistics.client.hud.weapon_platform;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.gui.resource.DEUiResources.Sheet;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.navigation.TacticalNavigationHeader;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.preferences.TacticalHudPreferences;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering.TacticalOreLabel;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering.TacticalTargetFrames;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering.TacticalWeaponGuides;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.sidebar.TacticalHudSidebars;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.ui.TacticalHudAppearancePanel;
import com.fish_dan_.data_energistics.client.render.overlay.PlatformOreRenderer;
import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.HudModule;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc.Action;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.config.client.hud.HudModuleStyle;

import com.lowdragmc.lowdraglib2.gui.hud.ModularHudLayer;
import com.lowdragmc.lowdraglib2.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.util.WindowDragHelper;
import com.lowdragmc.lowdraglib2.math.Size;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

/** LDLib2 owns both the persistent HUD tree and its interactive controls, layout and hit testing. */
public final class TacticalHudLayer {

    private static @Nullable TacticalHudLayer active;
    private final LocalPlayer player;
    private final ModularUI ui;
    private final ObjectList<Overlay> overlays = new ObjectArrayList<>(3);
    private final TacticalNavigationHeader navigation = new TacticalNavigationHeader();
    private final TacticalHudSidebars weapons = new TacticalHudSidebars();
    private final TacticalOreLabel ores = new TacticalOreLabel();
    private final UIElement root = new UIElement();
    private final UIElement toolbar = new UIElement();
    private final UIElement editor;
    private PlatformSnapshot displayed = PlatformSnapshot.EMPTY;
    private int width, height;
    private long preferencesRevision = -1;
    private boolean showEditor;
    private boolean interactive;

    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Data_Energistics.id("tactical_weapon_hud"), (ModularHudLayer) TacticalHudLayer::visibleUi);
    }

    public static void clear() {
        if (active != null) {
            active.ui.onRemoved();
            active = null;
        }
    }

    private static @Nullable ModularUI visibleUi() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui || client.screen != null || !PlatformClientState.snapshot.hud() ||
                !PlatformClientState.snapshot.hudEnabled())
            return null;
        return uiFor(client.player, false);
    }

    static ModularUI uiFor(LocalPlayer player, boolean appearance) {
        if (active == null || active.player != player) {
            clear();
            active = new TacticalHudLayer(player);
        }
        if (appearance) {
            active.showEditor = true;
            active.preferencesRevision = -1;
        }
        active.refresh();
        return active.ui;
    }

    private TacticalHudLayer(LocalPlayer player) {
        this.player = player;
        module(HudModule.GUIDES, new TacticalWeaponGuides());
        module(HudModule.TARGETS, new TacticalTargetFrames());
        module(HudModule.ORES, ores);
        root.addChildren(navigation, weapons);
        toolbar.addClass("platform-hud-toolbar");
        button(toolbar, "hud.data_energistics.weapon_platform.appearance", "platform-hud-appearance", () -> {
            showEditor = !showEditor;
            preferencesRevision = -1;
        });
        button(toolbar, "gui.data_energistics.weapon_platform.open", "platform-hud-open-platform", Action.OPEN::send);
        root.addChild(toolbar);
        editor = new TacticalHudAppearancePanel(() -> {
            showEditor = false;
            preferencesRevision = -1;
        });
        root.addChild(editor);
        ui = ModularUI.of(UI.of(root, ObjectList.of(Sheet.WEAPON_PLATFORM.get()), this::resize), player);
        ui.setTickWhileRending(true);
        root.addEventListener(UIEvents.TICK, event -> refresh());
    }

    private void module(HudModule module, UIElement element) {
        boolean world = module != HudModule.ORES;
        element.style(style -> style.zIndex(world ? -10 : 1));
        Label handle = label(element, Component.translatable(module.translationKey), module == HudModule.GUIDES ? 16 : 2,
                module == HudModule.TARGETS ? 120 : 140);
        overlays.add(new Overlay(module, element, handle, world));
        WindowDragHelper.setDragMove(handle, element, event -> interactive, event -> {
            HudModuleStyle old = TacticalHudPreferences.get(module);
            float actualScale = world ? 1 : viewportScale(element.getSizeWidth(), element.getSizeHeight(), old.scale());
            double availableX = world ? width : Math.max(1, width - element.getSizeWidth() * actualScale);
            double availableY = world ? height : Math.max(1, height - element.getSizeHeight() * actualScale);
            TacticalHudPreferences.set(module, old.toBuilder().x(Math.clamp(element.getLayoutX() / availableX, 0, 1))
                    .y(Math.clamp(element.getLayoutY() / availableY, 0, 1)).build());
        });
        root.addChild(element);
    }

    private Size resize(Size viewport) {
        width = viewport.width;
        height = viewport.height;
        root.layout(style -> style.width(width).height(height));
        preferencesRevision = -1;
        refresh();
        return viewport;
    }

    private void refresh() {
        if (width <= 0 || height <= 0) return;
        boolean interaction = Minecraft.getInstance().screen instanceof TacticalHudInteractionScreen;
        if (interaction != interactive) {
            interactive = interaction;
            preferencesRevision = -1;
        }
        PlatformSnapshot snapshot = PlatformClientState.snapshot;
        navigation.refresh(snapshot, player, width, height);
        weapons.refresh(snapshot, player, interactive, width, height);
        ores.setVisible(interactive || !PlatformOreRenderer.label().getString().isEmpty());
        if (preferencesRevision != TacticalHudPreferences.getRevision() ||
                !displayed.systems().hud().equals(snapshot.systems().hud())) {
            preferencesRevision = TacticalHudPreferences.getRevision();
            displayed = snapshot;
            for (var overlay : overlays) {
                UIElement element = overlay.element;
                HudModuleStyle style = TacticalHudPreferences.get(overlay.module);
                colorText(element, style.textColor());
                boolean world = overlay.world;
                int w = world ? width : 200;
                int h = world ? height : 18;
                float scale = world ? 1 : viewportScale(w, h, style.scale());
                at(element, (int) ((world ? width : width - w * scale) * style.x()),
                        (int) ((world ? height : height - h * scale) * style.y()), w, h);
                element.style(value -> value.transform2D(Transform2D.identity().pivot(0, 0).scale(scale)));
                if (!world)
                    element.style(value -> value.backgroundTexture(GuiTextureGroup.of(new ColorRectTexture(style.background()),
                            style.borderWidth() == 0 ? IGuiTexture.EMPTY :
                                    new ColorBorderTexture(-style.borderWidth(), style.borderColor()))));
                element.setDisplay(style.visible());
                overlay.handle.setDisplay(interactive);
            }
            toolbar.setDisplay(interactive);
            at(toolbar, (int) (width * 0.015), (int) (height * 0.015), 188, 20);
            float toolbarScale = viewportScale(188, 20, 1);
            toolbar.style(style -> style.transform2D(Transform2D.identity().pivot(0, 0).scale(toolbarScale)));
            editor.setDisplay(interactive && showEditor);
            float editorScale = viewportScale(TacticalHudAppearancePanel.WIDTH, TacticalHudAppearancePanel.HEIGHT, 1);
            at(editor, Math.max(0, (int) ((width - TacticalHudAppearancePanel.WIDTH * editorScale) / 2)),
                    (int) ((height - TacticalHudAppearancePanel.HEIGHT * editorScale) / 2), TacticalHudAppearancePanel.WIDTH,
                    TacticalHudAppearancePanel.HEIGHT);
            editor.style(style -> style.transform2D(Transform2D.identity().pivot(0, 0).scale(editorScale)));
        }
    }

    private record Overlay(HudModule module, UIElement element, Label handle, boolean world) {}

    private static void colorText(UIElement element, int color) {
        if (element instanceof Label label) label.textStyle(style -> style.textColor(color));
        for (UIElement child : element.getChildren()) colorText(child, color);
    }

    private static void button(UIElement parent, String key, String styleClass, Runnable action) {
        Button button = new Button();
        button.setText(Component.translatable(key));
        button.addClass("platform-action");
        button.addClass("platform-hud-action");
        button.addClass(styleClass);
        button.setOnClick(event -> action.run());
        parent.addChild(button);
    }

    private static Label label(UIElement parent, Component text, int y, int width) {
        Label label = new Label();
        label.setValue(text);
        label.addClass("platform-hud-label");
        at(label, 4, y, width, 12);
        parent.addChild(label);
        return label;
    }

    private static void at(UIElement element, int x, int y, int width, int height) {
        element.layout(style -> style.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
    }

    private float viewportScale(float moduleWidth, float moduleHeight, float zoom) {
        return Math.min(zoom * Math.min(width / 854f, height / 480f), Math.min(width / moduleWidth, height / moduleHeight));
    }
}
