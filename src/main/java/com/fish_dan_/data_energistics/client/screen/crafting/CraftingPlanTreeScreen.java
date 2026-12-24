package com.fish_dan_.data_energistics.client.screen.crafting;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Xml;
import com.fish_dan_.data_energistics.client.crafting.tree.export.PngExport;
import com.fish_dan_.data_energistics.client.crafting.tree.export.SvgExport;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphCanvas;
import com.fish_dan_.data_energistics.client.crafting.tree.render.GraphCanvas.Framing;
import com.fish_dan_.data_energistics.client.crafting.tree.render.PlanSkin;
import com.fish_dan_.data_energistics.client.crafting.tree.render.RelationTable;
import com.fish_dan_.data_energistics.client.crafting.tree.tooltip.NodeTooltip;
import com.fish_dan_.data_energistics.client.screen.GenericStackLookupScreen;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanLayout;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.PlanOverview;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView.Expansion;
import com.fish_dan_.data_energistics.common.menu.crafting.tree.CraftingPlanTreeMenu;
import com.fish_dan_.data_energistics.common.network.packets.crafting.tree.action.CraftingPlanTreeActionPayload.Action;
import com.fish_dan_.data_energistics.config.client.ClientConfigurations;
import com.fish_dan_.data_energistics.config.client.crafting.CraftingPlanTreePreferences;
import com.fish_dan_.data_energistics.integration.viewer.xei.RecipeViewer;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.utils.TextUtilities;

import appeng.api.stacks.GenericStack;
import appeng.client.gui.StackWithBounds;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;

import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;

/** New Minecraft container screen with a private LDLib2 root; it neither extends nor wraps an AE2 screen. */
public final class CraftingPlanTreeScreen extends AbstractContainerScreen<CraftingPlanTreeMenu> implements GenericStackLookupScreen {

    private CraftingPlanTreePreferences preferences = ClientConfigurations.CRAFTING_PLAN_TREE.get();
    private boolean missingOnly = this.preferences.missingOnly();
    private final Object2ObjectMap<String, Button> buttons = new Object2ObjectLinkedOpenHashMap<>();
    private @Nullable ModularUI modularUI;
    private @Nullable GraphCanvas canvas;
    private @Nullable Label titleLabel;
    private @Nullable Label statusLabel;
    private @Nullable ExecutorService layoutExecutor;
    private @Nullable CompletableFuture<Prepared> pending;
    private @Nullable CompletableFuture<Selection> requestedSelection;
    private @Nullable CraftingPlanGraph graph;
    private @Nullable NodeTooltip nodeTooltip;
    private @Nullable Prepared prepared;
    private @Nullable PlanLayout exportLayout;
    private Component localStatus = Component.empty();
    private int selected = -1;
    private int anchorId = -1;
    private @Nullable Vector2f anchorPosition;
    private @Nullable Framing pendingFraming;
    private boolean focusShortageAfterLayout;
    private @Nullable PlacedNode focusAfterLayout;
    private @Nullable Component shownCpu;
    private long shownCpuBytes;
    private int shownCoProcessors;
    private float cpuWidth;
    private boolean exportingFull;
    private boolean exportingSvg;
    private static final int CPU_PADDING = 4;
    private static final String[] MAIN = { "index", "missing", "target", "local", "fit", "more" };
    private static final int POPUP_ROW_HEIGHT = 14;
    private @Nullable RelationTable table;
    private @Nullable UIElement popupPanel;
    private boolean indexOpen;
    private boolean localMode;
    private boolean configuredIndex;
    private Popup popup = Popup.NONE;
    private double middleStartX;
    private double middleStartY;
    private boolean middleDown;
    private boolean middleDragged;
    private long observedRevision = -1;
    private boolean savedViewport;
    private float savedOffsetX;
    private float savedOffsetY;
    private float savedScale = 1;
    private boolean graphHasMissing;
    private PlanPanel panel = PlanPanel.forScreen(320, 240);

    public CraftingPlanTreeScreen(CraftingPlanTreeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        saveViewport();
        if (this.modularUI != null) this.modularUI.onRemoved();
        // Reserve sidebar space gradually. Crossing a one-pixel threshold must not collapse the graph.
        this.panel = PlanPanel.forScreen(this.width, this.height);
        this.imageWidth = this.panel.width();
        this.imageHeight = this.panel.height();
        if (!this.configuredIndex) {
            this.indexOpen = this.panel.split();
            this.configuredIndex = true;
        }
        super.init();
        if (this.layoutExecutor == null || this.layoutExecutor.isShutdown()) this.layoutExecutor = new ThreadPoolExecutor(1, 1, 0L,
                TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), task -> {
                    Thread thread = new Thread(task, "data-energistics-plan-tree-layout");
                    thread.setDaemon(true);
                    return thread;
                });
        try {
            mountUi();
        } catch (RuntimeException failure) {
            Data_Energistics.LOGGER.error("Cannot create plan-tree UI for session {}", this.menu.sessionId(), failure);
            feedback(text("graph_failed"));
            this.menu.request(Action.RETURN_LIST);
        }
    }

    private void mountUi() {
        this.buttons.clear();
        this.shownCpu = null;
        UI ui = Xml.CRAFTING_PLAN_TREE.createUI();
        ui.rootElement.layout(layout -> layout.width(this.imageWidth).height(this.imageHeight));
        ui.rootElement.style(style -> style.backgroundTexture(PlanSkin.panel()));
        this.titleLabel = DEUiResources.require(ui.rootElement, "title", Label.class);
        this.statusLabel = DEUiResources.require(ui.rootElement, "status", Label.class);
        place(this.titleLabel, 7, 4, this.imageWidth - 14, 13);
        place(this.statusLabel, 7, this.imageHeight - 41, this.imageWidth - 14, 13);
        Label help = DEUiResources.require(ui.rootElement, "help", Label.class);
        help.setText(text("help"));
        help.style(style -> style.tooltips(text("graph_zoom"), text("graph_pan"), text("graph_expand"), text("graph_search")));
        place(help, 7, this.imageHeight - 54, this.imageWidth - 14, 12);
        help.setDisplay(this.panel.help());
        float step = Math.min(66F, (this.imageWidth - 10F) / MAIN.length);
        for (int i = 0; i < MAIN.length; i++) {
            float bx = i < 3 ? 5 + i * step : this.imageWidth - 5 - (MAIN.length - i) * step;
            place(button(ui, MAIN[i]), bx, 20, step - 2, 17);
        }
        String[] footer = { "cancel", "replan", "cpu", "start" };
        float action = Math.min(74, (this.imageWidth - 18F) / 5F);
        this.cpuWidth = this.imageWidth - 18 - 3 * action;
        float x = 6;
        for (String name : footer) {
            float w = name.equals("cpu") ? this.cpuWidth : action;
            place(button(ui, name), x, this.imageHeight - 24, w, 18);
            x += w + 2;
        }
        this.popupPanel = new UIElement();
        this.popupPanel.addClass("plan-tree-popup-panel");
        this.popupPanel.style(s -> s.backgroundTexture(PlanSkin.panel()));
        this.popupPanel.setAllowHitTest(false);
        ui.rootElement.addChild(this.popupPanel);
        for (Popup page : Popup.values()) {
            for (String id : page.rows) if (!this.buttons.containsKey(id)) button(ui, id).setDisplay(false);
        }
        this.canvas = new GraphCanvas();
        this.table = new RelationTable(this::focusRelation);
        ui.rootElement.addChildAt(this.canvas, 0);
        ui.rootElement.addChildAt(this.table, 1);
        arrangeBody();
        RecipeViewer.bind(this.canvas.surface(), this::hoveredIngredient);
        bindButtons();
        this.modularUI = new ModularUI(ui, this.menu.getPlayer());
        this.modularUI.shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false);
        this.modularUI.setScreenAndInit(this);
        addRenderableWidget(this.modularUI.getWidget());
        setFocused(this.modularUI.getWidget());
        if (this.prepared != null && this.graph != null) {
            this.canvas.show(this.graph, this.prepared.layout());
            this.canvas.select(this.selected);
            // Recipe viewers temporarily remove this screen. Resume its last completed fold state.
            if (this.requestedSelection == null) this.requestedSelection = CompletableFuture.completedFuture(this.prepared.selection());
            if (this.savedViewport) this.canvas.setViewport(this.savedOffsetX, this.savedOffsetY, this.savedScale);
            else this.pendingFraming = Framing.OVERVIEW;
        }
        refreshTable();
        updatePopups();
        updateLabels();
    }

    private boolean popupOpen() {
        return this.popup != Popup.NONE;
    }

    private void arrangeBody() {
        if (this.canvas == null || this.table == null) return;
        var body = this.panel.body(this.indexOpen, this.localMode || this.missingOnly);
        place(this.canvas, body.x(), body.y(), body.graphWidth(), body.height());
        this.canvas.setDisplay(body.showGraph());
        place(this.table, body.tableX(), body.tableY(), body.tableWidth(), body.tableHeight());
        this.table.resize(body.tableWidth(), body.tableHeight());
        this.table.setDisplay(this.indexOpen);
    }

    private void refreshTable() {
        if (this.indexOpen && this.table != null && this.graph != null && this.prepared != null) {
            this.table.show(this.graph, this.selected, this.prepared.overview().processOrder(), this.missingOnly);
        }
    }

    private void toggleTable(boolean open, boolean search) {
        if (this.table == null) return;
        this.indexOpen = open;
        arrangeBody();
        if (!open) this.table.stopEditing();
        else {
            refreshTable();
            if (search) this.table.focusSearch();
        }
        if (this.canvas != null && this.canvas.isDisplayed()) {
            this.pendingFraming = Framing.OVERVIEW;
        }
        updateLabels();
    }

    private void focusRelation(RelationTable.Selection relation) {
        int id = relation.processId() >= 0 ? relation.processId() : relation.materialId();
        if (id < 0 || this.graph == null || this.prepared == null || this.canvas == null) return;
        this.selected = id;
        if (this.indexOpen && !this.panel.split()) toggleTable(false, false);
        if (this.table != null) {
            this.table.stopEditing();
            this.table.selectCell(relation.materialId(), relation.processId());
        }
        this.canvas.select(id);
        boolean shown = this.prepared.layout().nodes().stream().anyMatch(n -> n.id() == id);
        var related = this.prepared.overview().focusByMaterial().get(id);
        boolean hasVisibleRelated = related != null && this.prepared.layout().nodes().stream().anyMatch(n -> related.contains(n.id()));
        if (this.localMode || (!shown && !hasVisibleRelated)) {
            this.localMode = true;
            this.missingOnly = false;
            scheduleLocal();
        } else {
            // Global cards stay in the readable overview frame. Highlight the actual processes
            // of a material even when its material card is represented in the matrix, not drawn.
            this.pendingFraming = Framing.OVERVIEW;
        }
    }

    private void scheduleLocal() {
        arrangeBody();
        if (this.table != null) this.table.setRelated(this.localMode);
        this.pendingFraming = Framing.OVERVIEW;
        this.focusAfterLayout = null;
        schedule(UnaryOperator.identity(), false);
        updateLabels();
    }

    private void focusNode(PlacedNode node) {
        if (this.canvas == null) return;
        this.selected = node.id();
        this.canvas.select(this.selected);
        if (this.table != null) {
            this.table.stopEditing();
            this.table.select(this.selected);
        }
        if (this.indexOpen && !this.panel.split()) toggleTable(false, false);
        if (!this.localMode) {
            this.pendingFraming = Framing.OVERVIEW;
        } else if (this.canvas.getContentWidth() > 0) this.canvas.readAt(node);
        else this.focusAfterLayout = node;
    }

    private void frameNode(PlacedNode node) {
        if (this.canvas == null) return;
        if (!this.localMode) {
            this.canvas.frame(Framing.OVERVIEW);
            return;
        }
        if (this.missingOnly && this.canvas.showSmallShortageContext()) return;
        this.canvas.readAt(node);
    }

    private void focusTarget() {
        if (this.graph == null || this.prepared == null) return;
        this.selected = this.prepared.overview().goalNodeId();
        if (this.selected < 0) this.selected = this.graph.rootId();
        if (this.table != null) this.table.select(this.selected);
        if (this.localMode || this.missingOnly) {
            this.localMode = false;
            this.missingOnly = false;
            scheduleLocal();
        } else if (this.canvas != null) {
            this.canvas.select(this.selected);
            this.pendingFraming = Framing.OVERVIEW;
        }
    }

    private Button button(UI ui, String id) {
        Button button = DEUiResources.require(ui.rootElement, id, Button.class);
        var family = buttonFamily(id);
        button.setText(text(id));
        switch (id) {
            case "more", "popup_back", "cpu" -> {}
            case "index" -> button.style(style -> style.tooltips(text("index.tooltip"), text("matrix_locate_tip"), text("graph_search")));
            default -> button.style(style -> style.tooltips(text(id + ".tooltip")));
        }
        if (family == PlanSkin.Family.MENU) {
            button.addClass("plan-tree-popup");
            button.layout(layout -> layout.paddingLeft(4).paddingRight(4));
            button.text.layout(layout -> layout.flexGrow(1));
        } else if (family == PlanSkin.Family.CPU) {
            button.layout(layout -> layout.paddingLeft(CPU_PADDING).paddingRight(CPU_PADDING));
            button.text.layout(layout -> layout.flexGrow(1).marginHorizontal(0));
            button.textStyle(style -> style.textWrap(TextWrap.HIDE));
        }
        PlanSkin.applyButton(button, family, false);
        this.buttons.put(id, button);
        return button;
    }

    private static PlanSkin.Family buttonFamily(String id) {
        return switch (id) {
            case "cpu" -> PlanSkin.Family.CPU;
            case "cancel", "replan", "start" -> PlanSkin.Family.DIALOG;
            case "index", "missing", "target", "local", "fit", "more" -> PlanSkin.Family.TOOLBAR;
            default -> PlanSkin.Family.MENU;
        };
    }

    private void refreshButtonSkins() {
        this.buttons.forEach((id, b) -> PlanSkin.applyButton(b, buttonFamily(id), switch (id) {
            case "index" -> this.indexOpen;
            case "missing" -> this.missingOnly;
            case "local" -> this.localMode;
            case "more" -> popupOpen();
            default -> false;
        }));
    }

    private static void place(UIElement element, float x, float y, float width, float height) {
        element.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
    }

    private void bindButtons() {
        this.buttons.get("index").setOnClick(event -> toggleTable(!this.indexOpen, false));
        this.buttons.get("target").setOnClick(event -> focusTarget());
        this.buttons.get("more").setOnClick(event -> showPopup(popupOpen() ? Popup.NONE : Popup.MORE));
        this.buttons.get("cancel").setOnClick(event -> this.menu.request(Action.CANCEL));
        this.buttons.get("start").setOnClick(event -> { if (this.menu.startable) this.menu.request(Action.START); });
        this.buttons.get("replan").setOnClick(event -> this.menu.request(Action.REPLAN));
        this.buttons.get("list").setOnClick(event -> this.menu.request(Action.RETURN_LIST));
        this.buttons.get("cpu").setOnClick(event -> this.menu.request(Action.NEXT_CPU));
        this.buttons.get("cpu").addEventListener(UIEvents.MOUSE_DOWN, event -> { if (event.button == 1) this.menu.request(Action.PREVIOUS_CPU); });
        this.buttons.get("missing").setOnClick(event -> {
            this.missingOnly = !this.missingOnly;
            arrangeBody();
            this.pendingFraming = Framing.OVERVIEW;
            this.focusShortageAfterLayout = this.missingOnly;
            schedule(UnaryOperator.identity(), false);
        });
        this.buttons.get("local").setOnClick(event -> {
            if (this.graph == null || this.prepared == null) return;
            closePopups();
            this.localMode = !this.localMode;
            if (this.missingOnly) this.missingOnly = false;
            if (this.selected < 0) this.selected = this.prepared.overview().goalNodeId();
            scheduleLocal();
        });
        this.buttons.get("expand").setOnClick(event -> {
            closePopups();
            schedule(selection -> new Selection(selection.projection(), Expansion.empty()), false);
        });
        this.buttons.get("collapse").setOnClick(event -> {
            closePopups();
            schedule(selection -> new Selection(selection.projection(), selection.projection().recursiveCollapsed(
                    selection.expansion(), selection.projection().graph().rootId(), true)), false);
        });
        this.buttons.get("fit").setOnClick(event -> {
            if (this.indexOpen && !this.panel.split()) toggleTable(false, false);
            this.focusAfterLayout = null;
            this.pendingFraming = Framing.FIT;
        });
        this.buttons.get("preferences").setText(text("preferences").copy().append("  ›"));
        this.buttons.get("preferences").setOnClick(event -> showPopup(Popup.PREFERENCES));
        this.buttons.get("screenshot").setText(text("screenshot").copy().append("  ›"));
        this.buttons.get("screenshot").setOnClick(event -> showPopup(Popup.EXPORT));
        this.buttons.get("popup_back").setOnClick(event -> showPopup(Popup.MORE));
        this.buttons.get("export_visible").setOnClick(event -> export(false, false));
        this.buttons.get("export_full").setOnClick(event -> export(true, false));
        this.buttons.get("export_svg_visible").setOnClick(event -> export(false, true));
        this.buttons.get("export_svg_full").setOnClick(event -> export(true, true));
        this.buttons.get("pref_missing").setOnClick(event -> {
            this.preferences = new CraftingPlanTreePreferences(this.preferences.autoExpandBudget(), this.preferences.compact(),
                    !this.preferences.missingOnly(), this.preferences.screenshotAmounts());
            ClientConfigurations.CRAFTING_PLAN_TREE.save(this.preferences);
            updateLabels();
        });
        this.buttons.get("pref_amounts").setOnClick(event -> {
            this.preferences = new CraftingPlanTreePreferences(this.preferences.autoExpandBudget(), this.preferences.compact(),
                    this.preferences.missingOnly(), !this.preferences.screenshotAmounts());
            ClientConfigurations.CRAFTING_PLAN_TREE.save(this.preferences);
            updateLabels();
        });
        this.buttons.get("pref_budget").setOnClick(event -> {
            int budget = this.preferences.autoExpandBudget() >= 4096 ? 64 : this.preferences.autoExpandBudget() * 2;
            this.preferences = new CraftingPlanTreePreferences(budget, this.preferences.compact(),
                    this.preferences.missingOnly(), this.preferences.screenshotAmounts());
            ClientConfigurations.CRAFTING_PLAN_TREE.save(this.preferences);
            updateLabels();
        });
    }

    private void updatePopups() {
        boolean open = popupOpen();
        if (this.popupPanel != null) this.popupPanel.setDisplay(open);
        if (open) {
            String[] rows = this.popup.rows;
            int width = Math.clamp(this.imageWidth - 14, 1, 126);
            int height = rows.length * POPUP_ROW_HEIGHT + 7;
            int x = this.imageWidth - 7 - width;
            int y = Math.max(4, Math.min(38, this.imageHeight - height - 6));
            if (this.popupPanel != null) place(this.popupPanel, x, y, width, height);
            for (int i = 0; i < rows.length; i++) {
                Button button = this.buttons.get(rows[i]);
                place(button, x + 3, y + 3 + i * POPUP_ROW_HEIGHT, Math.max(1, width - 6), POPUP_ROW_HEIGHT);
                button.setDisplay(true);
            }
        }
        this.buttons.get("more").style(style -> {
            if (open) style.tooltips();
            else style.tooltips(text("more.tooltip"), text("graph_zoom"), text("graph_pan"), text("graph_expand"), text("graph_search"));
        });
        if (this.canvas != null) this.canvas.setActive(!open);
        if (this.table != null) this.table.setActive(!open);
        refreshButtonSkins();
    }

    private void showPopup(Popup popup) {
        for (String id : this.popup.rows) this.buttons.get(id).setDisplay(false);
        this.popup = popup;
        updatePopups();
    }

    private void closePopups() {
        if (popupOpen()) showPopup(Popup.NONE);
    }

    private boolean overPopup(double x, double y) {
        if (this.buttons.get("more").isMouseOverElement((float) x, (float) y)) return true;
        for (String id : this.popup.rows) if (this.buttons.get(id).isMouseOverElement((float) x, (float) y)) return true;
        return this.popupPanel != null && this.popupPanel.isMouseOverElement((float) x, (float) y);
    }

    private void schedule(UnaryOperator<Selection> fold, boolean reset) {
        if (this.graph == null || this.layoutExecutor == null) return;
        if (this.pending != null) this.pending.cancel(true);
        this.exportingFull = false;
        CraftingPlanGraph graph = this.graph;
        boolean missing = this.missingOnly;
        boolean local = this.localMode;
        int focus = this.selected;
        int budget = this.preferences.autoExpandBudget();
        this.localStatus = text("layout_loading");
        if (reset || this.requestedSelection == null) {
            if (this.requestedSelection != null) this.requestedSelection.cancel(true);
            this.requestedSelection = CompletableFuture.supplyAsync(() -> {
                CraftingPlanGraphView view = new CraftingPlanGraphView(graph, false);
                return new Selection(view, view.initialExpansion(budget));
            }, this.layoutExecutor);
        }
        // User intent is sequenced independently of the last displayed layout. Cancelling an obsolete layout
        // must not discard a preceding expand action, even while the initial projection is still being built.
        this.requestedSelection = this.requestedSelection.thenApplyAsync(fold, this.layoutExecutor);
        Prepared previous = this.prepared;
        this.pending = this.requestedSelection.thenApplyAsync(selection -> {
            // A focus or shortage change can reuse the overview only while the same fold state is current.
            var overview = previous != null && previous.selection() == selection ? previous.overview() :
                    PlanOverview.compute(selection.projection().visible(selection.expansion(), false));
            // Missing-only keeps the exact existing dependency projection, not a misleading
            // overview containing all processes. Full matrix data remains available on clearing.
            var actual = missing ? PlanLayout.compute(selection.projection().visible(selection.expansion(), true)) :
                    local ? PlanOverview.focus(selection.projection().visible(Expansion.empty(), false), focus >= 0 ? focus : overview.goalNodeId()) : overview.layout();
            return new Prepared(selection, actual, overview);
        }, this.layoutExecutor);
    }

    private void refreshGraph() {
        if (this.observedRevision != this.menu.planRevision) {
            this.observedRevision = this.menu.planRevision;
            this.graph = null;
            this.localMode = false;
            this.focusAfterLayout = null;
            this.focusShortageAfterLayout = false;
            this.nodeTooltip = null;
            this.prepared = null;
            if (this.canvas != null) this.canvas.clearGraph();
            if (this.table != null) this.table.clear();
            this.savedViewport = false;
            this.exportLayout = null;
            this.exportingFull = false;
            if (this.pending != null) this.pending.cancel(true);
            this.pending = null;
            if (this.requestedSelection != null) this.requestedSelection.cancel(true);
            this.requestedSelection = null;
            this.anchorId = -1;
            this.selected = -1;
        }
        CraftingPlanGraph received = this.menu.graph();
        if (received != null && received != this.graph) {
            this.graph = received;
            this.nodeTooltip = new NodeTooltip(received);
            this.graphHasMissing = received.nodes().stream().anyMatch(node -> node instanceof Material material && (material.missing().signum() > 0 || material.unresolved().signum() > 0));
            this.pendingFraming = Framing.OVERVIEW;
            schedule(UnaryOperator.identity(), true);
        }
        CompletableFuture<Prepared> pending = this.pending;
        if (pending != null && pending.isDone()) {
            this.pending = null;
            try {
                Prepared next = pending.join();
                if (this.exportingFull) {
                    this.exportingFull = false;
                    this.exportLayout = next.layout();
                } else {
                    this.prepared = next;
                    if (this.selected < 0) this.selected = next.overview().goalNodeId();
                    refreshTable();
                    if (this.canvas != null && this.graph != null) {
                        this.canvas.show(this.graph, next.layout());
                        this.canvas.select(this.selected);
                        if (this.focusShortageAfterLayout) {
                            this.focusShortageAfterLayout = false;
                            PlacedNode first = next.layout().nodes().stream().filter(n -> n.viewNode().sourceNode() instanceof Material m && (m.missing().signum() > 0 || m.unresolved().signum() > 0)).findFirst().orElse(null);
                            if (first != null) focusNode(first);
                        }
                        if (this.anchorPosition != null && this.anchorId >= 0) {
                            for (PlacedNode node : next.layout().nodes()) if (node.id() == this.anchorId) {
                                Vector2f position = this.canvas.screenPosition(node);
                                this.canvas.setViewport(this.canvas.getOffsetX() + (position.x - this.anchorPosition.x) / this.canvas.getScale(),
                                        this.canvas.getOffsetY() + (position.y - this.anchorPosition.y) / this.canvas.getScale(), this.canvas.getScale());
                                break;
                            }
                        }
                    }
                }
                this.anchorPosition = null;
                this.anchorId = -1;
                this.localStatus = Component.empty();
            } catch (CompletionException failure) {
                Data_Energistics.LOGGER.error("Plan-tree layout failed for session {} revision {}", this.menu.sessionId(), this.menu.planRevision, failure.getCause());
                this.localStatus = text("layout_failed");
                this.exportingFull = false;
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        refreshGraph();
        updateLabels();
        if (this.canvas != null && this.canvas.isDisplayed()) {
            var expected = this.panel.body(this.indexOpen, this.localMode || this.missingOnly);
            boolean layoutSettled = Math.abs(this.canvas.getSizeWidth() - expected.graphWidth()) <= 2 && Math.abs(this.canvas.getSizeHeight() - expected.height()) <= 2;
            if (layoutSettled && this.pendingFraming != null && this.pending == null && this.prepared != null && this.canvas.getContentWidth() > 0 && this.canvas.getContentHeight() > 0) {
                this.canvas.frame(this.pendingFraming);
                this.pendingFraming = null;
            }
            if (this.focusAfterLayout != null && this.canvas.getContentWidth() > 0 && this.canvas.getContentHeight() > 0) {
                frameNode(this.focusAfterLayout);
                this.focusAfterLayout = null;
            }
            this.canvas.highlight(popupOpen() ? null : this.canvas.nodeAt(mouseX, mouseY));
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.nodeTooltip != null) {
            PlacedNode hovered = this.canvas != null && this.canvas.isDisplayed() && !popupOpen() && !this.middleDown && (this.modularUI == null || !this.modularUI.getDragHandler().isDragging()) ? this.canvas.nodeAt(mouseX, mouseY) : null;
            if (hovered == null) this.nodeTooltip.hide();
            else {
                var hit = this.canvas.iconAt(hovered, mouseX, mouseY);
                this.nodeTooltip.render(graphics, this.font, hovered, hit == null ? null : hit.port(), mouseX, mouseY);
            }
        }
        PlanLayout export = this.exportLayout;
        if (export != null && this.graph != null) {
            this.exportLayout = null;
            if (this.exportingSvg) SvgExport.export(this.graph, export, this.preferences.screenshotAmounts(), this::feedback);
            else PngExport.export(this.graph, export, this.preferences.screenshotAmounts(), this::feedback);
        }
    }

    private void updateLabels() {
        if (this.buttons.containsKey("local")) this.buttons.get("local").setText(text(this.localMode ? "global" : "local"));
        if (this.titleLabel == null || this.statusLabel == null) return;
        CraftingPlanGraph graph = this.graph;
        this.titleLabel.setText(graph == null ? text("title") : Component.translatable("gui.data_energistics.plan_tree.heading",
                graph.header().target().getDisplayName(), graph.header().requested().text(),
                graph.header().bytes().text(), FormattingUtils.formatDuration(graph.header().planningNanos())));
        Component message = this.localStatus;
        if (this.menu.planning) message = text("loading");
        else if (!this.menu.graphError.getString().isEmpty()) message = this.menu.graphError;
        else if (!this.menu.status.getString().isEmpty()) message = this.menu.status;
        else if (this.menu.submitError.result() != null && !this.menu.submitError.result().successful()) {
            var error = this.menu.submitError.result();
            message = Component.translatable("gui.data_energistics.plan_tree.submit_failed", String.valueOf(error.errorCode()), String.valueOf(error.errorDetail()));
        } else if (graph == null && this.menu.resultReady) {
            message = text("loading");
        } else if (message.getString().isEmpty() && graph != null) {
            message = Component.translatable("gui.data_energistics.plan_tree.summary", text("kind." + graph.header().kind().name().toLowerCase(Locale.ROOT)),
                    this.prepared == null ? 0 : this.prepared.layout().nodes().size(), graph.nodes().size());
            if (!graph.header().diagnostic().getString().isEmpty()) message = message.copy().append(" · ").append(graph.header().diagnostic());
            if (this.missingOnly && !this.graphHasMissing) message = message.copy().append(" · ").append(text("no_missing"));
            else if (!this.localMode && !this.missingOnly) message = message.copy().append(" · ").append(text("overview_scope"));
        }
        this.statusLabel.setText(message);
        this.buttons.get("start").setActive(this.menu.startable);
        this.buttons.get("list").setActive(this.menu.resultReady && !this.menu.planning);
        this.buttons.get("replan").setActive(!this.menu.planning);
        updateCpu();
        this.buttons.get("index").setText(text(this.indexOpen ? "index_close" : "index"));
        this.buttons.get("missing").setText(text(this.missingOnly ? "missing_on" : "missing"));
        this.buttons.get("pref_missing").setText(Component.translatable("gui.data_energistics.plan_tree.pref_missing_value", text(this.preferences.missingOnly() ? "enabled" : "disabled")));
        this.buttons.get("pref_amounts").setText(Component.translatable("gui.data_energistics.plan_tree.pref_amounts_value", text(this.preferences.screenshotAmounts() ? "enabled" : "disabled")));
        this.buttons.get("pref_budget").setText(Component.translatable("gui.data_energistics.plan_tree.pref_budget_value", this.preferences.autoExpandBudget()));
        refreshButtonSkins();
    }

    private void updateCpu() {
        Button button = this.buttons.get("cpu");
        button.setActive(this.menu.resultReady && !this.menu.planning);
        var name = this.menu.cpuName;
        long bytes = this.menu.cpuBytes;
        int coProcessors = this.menu.cpuCoProcessors;
        if (name.equals(this.shownCpu) && bytes == this.shownCpuBytes && coProcessors == this.shownCoProcessors) return;
        this.shownCpu = name;
        this.shownCpuBytes = bytes;
        this.shownCoProcessors = coProcessors;

        var labelFont = button.text.getFont();
        var textStyle = button.text.getTextStyle();
        int width = Math.max(0, (int) ((this.cpuWidth - 2 * CPU_PADDING - 1) * labelFont.lineHeight / textStyle.fontSize()));
        String nameText = name.getString();
        Component heading = nameText.isBlank() ? text("cpu") : Component.translatable("gui.data_energistics.plan_tree.cpu_name", name);
        Component caption = heading;
        if (labelFont.width(TextUtilities.withFont(heading, textStyle.font())) > width) {
            caption = nameText.isBlank() ? heading : name;
            if (labelFont.width(TextUtilities.withFont(caption, textStyle.font())) > width) {
                var fontStyle = Style.EMPTY.withFont(textStyle.font());
                int budget = width - labelFont.width(Component.literal("…").setStyle(fontStyle));
                caption = budget < 0 ? Component.empty() : Component.literal(labelFont.getSplitter().plainHeadByWidth(caption.getString(), budget, fontStyle) + "…");
            }
        }
        button.setText(caption);
        var lines = new ObjectArrayList<Component>(5);
        lines.add(heading);
        if (bytes > 0 || coProcessors > 0) {
            lines.add(Component.translatable("gui.data_energistics.plan_tree.cpu_storage", FormattingUtils.format(bytes)).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.data_energistics.plan_tree.cpu_coprocessors", coProcessors).withStyle(ChatFormatting.GRAY));
        }
        lines.add(text("cpu_next"));
        lines.add(text("cpu_previous"));
        button.style(style -> style.tooltips(lines.toArray(Component[]::new)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (popupOpen() && !overPopup(mouseX, mouseY)) {
            closePopups();
            return true;
        }
        if (this.canvas != null && this.canvas.isDisplayed() && !popupOpen()) {
            if (button == 2 && this.canvas.isMouseOverContent((float) mouseX, (float) mouseY)) {
                this.middleDown = true;
                this.middleDragged = false;
                this.middleStartX = mouseX;
                this.middleStartY = mouseY;
            }
            PlacedNode node = this.canvas.nodeAt(mouseX, mouseY);
            if (node != null && (button == 0 || button == 1)) {
                this.selected = node.id();
                this.canvas.select(this.selected);
                if (this.table != null) {
                    this.table.stopEditing();
                    if (this.indexOpen) this.table.select(this.selected);
                }
                if (hasShiftDown()) {
                    if (this.prepared != null && node.viewNode().expandable()) {
                        this.anchorId = node.id();
                        this.anchorPosition = this.canvas.screenPosition(node);
                        boolean recursive = hasControlDown();
                        schedule(selection -> new Selection(selection.projection(), recursive ? selection.projection().recursiveCollapsed(selection.expansion(), node.id(), button == 1) : selection.projection().setCollapsed(selection.expansion(), node.id(), button == 1)), false);
                    }
                    return true;
                }
                var hit = this.canvas.iconAt(node, mouseX, mouseY);
                if (hit != null && !RecipeViewer.show(new GenericStack(hit.key(), 1), button == 0)) feedback(text("viewer_unavailable"));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        return popupOpen() || super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 2 && this.middleDown && Math.hypot(mouseX - this.middleStartX, mouseY - this.middleStartY) > 3) this.middleDragged = true;
        // This screen owns its UI, so LDLib2's menu-holder drag forwarding does not apply.
        if (this.modularUI != null && this.modularUI.getWidget().mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled;
        if (this.modularUI != null && this.modularUI.getDragHandler().isDragging()) {
            // A captured drag must end even when the pointer has left the UI window.
            this.modularUI.getWidget().mouseReleased(mouseX, mouseY, button);
            setDragging(false);
            handled = true;
        } else {
            handled = super.mouseReleased(mouseX, mouseY, button);
        }
        if (button == 2 && this.middleDown) {
            if (!this.middleDragged && this.canvas != null && this.canvas.isMouseOverElement((float) mouseX, (float) mouseY)) this.canvas.frame(Framing.FIT);
            this.middleDown = false;
            return true;
        }
        return handled;
    }

    public boolean cycleRelatedPage(int direction) {
        return !popupOpen() && this.nodeTooltip != null && this.nodeTooltip.cycleRelatedPage(direction);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (hasControlDown() && key == GLFW.GLFW_KEY_F) {
            closePopups();
            toggleTable(true, true);
            return true;
        }
        if (this.indexOpen && this.table != null && this.table.editing()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) this.table.stopEditing();
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) this.table.firstMatch();
            else super.keyPressed(key, scan, modifiers);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || this.minecraft != null && this.minecraft.options.keyInventory.matches(key, scan)) {
            if (popupOpen()) closePopups();
            else if (this.indexOpen && !this.panel.split()) toggleTable(false, false);
            else this.menu.request(Action.CANCEL);
            return true;
        }
        if (popupOpen()) return super.keyPressed(key, scan, modifiers);
        if (key == GLFW.GLFW_KEY_HOME) {
            focusTarget();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (this.indexOpen && !this.panel.split()) return true;
            if (this.menu.startable) this.menu.request(Action.START);
            return true;
        }
        if (key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP && this.prepared != null && this.canvas != null && this.canvas.isDisplayed()) {
            navigate(key);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void navigate(int key) {
        if (this.prepared == null || this.canvas == null || this.graph == null) return;
        var nodes = this.prepared.layout().nodes();
        if (nodes.isEmpty()) return;
        PlacedNode current = nodes.stream().filter(node -> node.id() == this.selected).findFirst()
                .orElseGet(() -> nodes.stream().filter(node -> node.id() == this.graph.rootId()).findFirst().orElse(nodes.getFirst()));
        PlacedNode best = current;
        double score = Double.POSITIVE_INFINITY;
        var linked = new IntOpenHashSet();
        if ((key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
            for (var edge : this.prepared.layout().edges()) {
                if (edge.source() == current.id()) linked.add(edge.target());
                if (edge.target() == current.id()) linked.add(edge.source());
            }
        }
        boolean followedWire = false;
        for (PlacedNode candidate : nodes) {
            double dx = candidate.x() - current.x();
            double dy = candidate.y() - current.y();
            boolean direction = switch (key) {
                case GLFW.GLFW_KEY_LEFT -> dx < 0;
                case GLFW.GLFW_KEY_RIGHT -> dx > 0;
                case GLFW.GLFW_KEY_UP -> dy < 0;
                default -> dy > 0;
            };
            double distance = dx * dx + dy * dy;
            boolean onWire = linked.contains(candidate.id());
            if (direction && ((!followedWire && onWire) || onWire == followedWire && distance < score)) {
                followedWire = onWire;
                score = distance;
                best = candidate;
            }
        }
        focusNode(best);
    }

    private void export(boolean full, boolean svg) {
        closePopups();
        if (this.graph == null || this.prepared == null || this.pending != null || this.layoutExecutor == null) return;
        this.exportingSvg = svg;
        if (!full) {
            this.exportLayout = this.prepared.layout();
            return;
        }
        Prepared prepared = this.prepared;
        this.exportingFull = true;
        this.localStatus = text("export_loading");
        this.pending = CompletableFuture.supplyAsync(() -> new Prepared(prepared.selection(),
                PlanLayout.compute(prepared.selection().projection().visible(Expansion.empty(), false)),
                prepared.overview()), this.layoutExecutor);
    }

    public Rect2i panelBounds() {
        return new Rect2i(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    public @Nullable GenericStack hoveredIngredient() {
        if (this.minecraft == null) return null;
        var window = this.minecraft.getWindow();
        double mouseX = this.minecraft.mouseHandler.xpos() * this.width / window.getScreenWidth();
        double mouseY = this.minecraft.mouseHandler.ypos() * this.height / window.getScreenHeight();
        StackWithBounds stack = dataEnergistics$getGenericStackUnderMouse(mouseX, mouseY);
        return stack == null ? null : stack.stack();
    }

    @Override
    public @Nullable StackWithBounds dataEnergistics$getGenericStackUnderMouse(double mouseX, double mouseY) {
        if (this.canvas == null || !this.canvas.isDisplayed() || hasShiftDown() || popupOpen()) return null;
        PlacedNode node = this.canvas.nodeAt(mouseX, mouseY);
        if (node == null) return null;
        var hit = this.canvas.iconAt(node, mouseX, mouseY);
        return hit == null ? null : new StackWithBounds(new GenericStack(hit.key(), 1), hit.bounds());
    }

    private void feedback(Component message) {
        this.localStatus = message;
        if (this.minecraft != null && this.minecraft.player != null) this.minecraft.player.sendSystemMessage(message);
    }

    @Override
    public void onClose() {
        this.menu.request(Action.CANCEL);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float tick, int x, int y) {}

    @Override
    protected void renderLabels(GuiGraphics graphics, int x, int y) {}

    @Override
    public void removed() {
        saveViewport();
        if (this.pending != null) this.pending.cancel(true);
        this.pending = null;
        if (this.requestedSelection != null) this.requestedSelection.cancel(true);
        this.requestedSelection = null;
        if (this.layoutExecutor != null) this.layoutExecutor.shutdownNow();
        this.exportingFull = false;
        super.removed();
    }

    private void saveViewport() {
        if (this.canvas != null && this.prepared != null) {
            this.savedOffsetX = this.canvas.getOffsetX();
            this.savedOffsetY = this.canvas.getOffsetY();
            this.savedScale = this.canvas.getScale();
            this.savedViewport = true;
        }
    }

    private static Component text(String suffix) {
        return Component.translatable("gui.data_energistics.plan_tree." + suffix);
    }

    private enum Popup {

        NONE(),
        MORE("expand", "collapse", "preferences", "screenshot", "list"),
        PREFERENCES("popup_back", "pref_missing", "pref_amounts", "pref_budget"),
        EXPORT("popup_back", "export_full", "export_visible", "export_svg_full", "export_svg_visible");

        private final String[] rows;

        Popup(String... rows) {
            this.rows = rows;
        }
    }

    private record Selection(CraftingPlanGraphView projection, Expansion expansion) {}

    private record Prepared(Selection selection, PlanLayout layout, PlanOverview overview) {}
}
