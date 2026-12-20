package com.fish_dan_.data_energistics.client.screen.crafting.confirm;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.client.crafting.confirm.presentation.TrinityCraftConfirmPresentationState;
import com.fish_dan_.data_energistics.client.screen.GenericStackLookupScreen;
import com.fish_dan_.data_energistics.common.crafting.display.CraftingDisplayAmount;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressPhase;
import com.fish_dan_.data_energistics.common.menu.crafting.TrinityCraftConfirmMenuState;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.cycle.model.TrinityCraftingCycleSummary;
import com.fish_dan_.data_energistics.common.menu.crafting.tree.session.CraftingPlanSessionTransfer;
import com.fish_dan_.data_energistics.integration.viewer.xei.RecipeViewer;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEventListener;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.StackWithBounds;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftErrorScreen;
import appeng.client.gui.style.StyleManager;
import appeng.core.localization.GuiText;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingPlanSummary;
import appeng.menu.me.crafting.CraftingPlanSummaryEntry;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;

/** NBT-authored crafting confirmation page used while the current Grid publishes a Trinity CPU. */
public final class TrinityCraftConfirmScreen extends AbstractContainerScreen<CraftConfirmMenu>
                                             implements GenericStackLookupScreen, TrinityCraftConfirmPresentationState {

    private static final int AUTHORED_WIDTH = 256;
    private static final int AUTHORED_HEIGHT = 256;
    private static final String TRANSLATION_PREFIX = "gui.data_energistics.craft_confirm.";

    private final ModularUI modularUI;
    private final TrinityCraftConfirmMaterialTable materialTable;
    private final Button cpuButton;
    private final Button cancelButton;
    private final Button treeButton;
    private final Button startButton;
    private final Label statusLabel;
    private final Label metricsLabel;
    private final Label headingLabel;
    private final Label cpuStatsLabel;
    private final Label diagnosticLabel;
    private long observedRevision = -1L;
    private @Nullable AEKey hoveredCycleKey;
    private int selectedRelatedCycleIndex;
    private Component statusTooltip = Component.empty();
    private Component cpuStatsTooltip = Component.empty();
    private Component diagnosticTooltip = Component.empty();

    TrinityCraftConfirmScreen(CraftConfirmMenu menu,
                              Inventory inventory,
                              Component title) {
        super(menu, inventory, title);
        UI ui = Template.CRAFT_CONFIRM.get().createUI();
        var root = ui.rootElement;
        this.cpuButton = DEUiResources.require(root, "trinity_craft_confirm_cpu", Button.class);
        this.cancelButton = DEUiResources.require(root, "trinity_craft_confirm_cancel", Button.class);
        this.treeButton = DEUiResources.require(root, "trinity_craft_confirm_tree", Button.class);
        this.startButton = DEUiResources.require(root, "trinity_craft_confirm_start", Button.class);
        this.statusLabel = DEUiResources.require(root, "trinity_craft_confirm_status", Label.class);
        this.metricsLabel = DEUiResources.require(root, "trinity_craft_confirm_metrics", Label.class);
        this.headingLabel = DEUiResources.require(root, "trinity_craft_confirm_heading", Label.class);
        this.cpuStatsLabel = DEUiResources.require(root, "trinity_craft_confirm_cpu_stats", Label.class);
        this.diagnosticLabel = DEUiResources.require(root, "trinity_craft_confirm_diagnostic", Label.class);

        this.materialTable = new TrinityCraftConfirmMaterialTable(
                DEUiResources.require(root, "trinity_craft_confirm_scrollbar", Scroller.Vertical.class),
                this::data_energistics$selectedCycleOrdinal);
        root.addChildAt(this.materialTable, 0);
        this.modularUI = ModularUI.of(ui, menu.getPlayer());
        this.modularUI.shouldCloseOnEsc(false).shouldCloseOnKeyInventory(false);

        configureButton(this.cancelButton, text("cancel"), event -> {
            if (Screen.hasShiftDown()) favoriteMissingMaterials();
            this.menu.goBack();
        });
        configureButton(this.treeButton, text("tree"), event -> ((CraftingPlanSessionTransfer) this.menu).data_energistics$openPlanTree());
        configureButton(this.startButton, text("start"), event -> {
            if (!this.modularUI.isRemoved() && this.startButton.isActive()) {
                this.menu.startJob();
            }
        });
        this.cpuButton.setOnClick(event -> this.menu.cycleSelectedCPU(true));
        this.cpuButton.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == 1 && !this.modularUI.isRemoved() && this.cpuButton.isActive()) {
                this.menu.cycleSelectedCPU(false);
                event.stopPropagation();
            }
        });
        setTooltip(this.cpuButton, Component.translatable("gui.data_energistics.plan_tree.cpu.tooltip"));
        setTooltip(this.cancelButton, Component.translatable("gui.data_energistics.plan_tree.cancel.tooltip"));
        setTooltip(this.treeButton, Component.translatable("gui.data_energistics.plan_tree.open"));
        setTooltip(this.startButton, Component.translatable("gui.data_energistics.plan_tree.start.tooltip"));
    }

    @Override
    protected void init() {
        this.imageWidth = AUTHORED_WIDTH;
        this.imageHeight = AUTHORED_HEIGHT;
        super.init();
        this.modularUI.setScreenAndInit(this);
        addRenderableWidget(this.modularUI.getWidget());
        setFocused(this.modularUI.getWidget());
        updateAuthoredPresentation();
    }

    private static void configureButton(Button button,
                                        Component text,
                                        UIEventListener action) {
        button.setText(text);
        button.setOnClick(action);
    }

    private static void setTooltip(Button button, Component tooltip) {
        button.text.style(style -> style.tooltips(tooltip));
        button.style(style -> style.tooltips(tooltip));
    }

    private void favoriteMissingMaterials() {
        CraftingPlanSummary plan = this.menu.getPlan();
        if (plan == null) {
            return;
        }
        for (CraftingPlanSummaryEntry entry : plan.getEntries()) {
            if (entry.getMissingAmount() > 0L) {
                RecipeViewer.favorite(new GenericStack(entry.getWhat(), 1L));
            }
        }
    }

    private boolean refreshBeforeRender() {
        var submitResult = this.menu.submitError.result();
        var errorCode = submitResult == null ? null : submitResult.errorCode();
        if (errorCode != null) {
            CraftConfirmScreen parent = new CraftConfirmScreen(
                    this.menu,
                    this.menu.getPlayerInventory(),
                    this.title,
                    StyleManager.loadStyleDoc("/screens/craft_confirm.json"));
            Minecraft.getInstance().setScreen(new CraftErrorScreen(parent, errorCode, submitResult.errorDetail()));
            return false;
        }
        updateAuthoredPresentation();
        return true;
    }

    private void updateAuthoredPresentation() {
        TrinityCraftConfirmMenuState state = (TrinityCraftConfirmMenuState) this.menu;
        CraftingPlanSessionTransfer session = (CraftingPlanSessionTransfer) this.menu;
        boolean hasTrinityCpu = session.data_energistics$hasTrinityCpu();
        CraftingPlanSummary plan = this.menu.getPlan();
        TrinityCraftingCycleSummary summary = state.data_energistics$cycleSummary();
        refreshRevision(state, summary);
        this.materialTable.setPlan(plan, summary);

        this.headingLabel.setText(heading(state, plan));
        this.cancelButton.setText(Screen.hasShiftDown() ? text("favorite_missing") : text("cancel"));
        setTooltip(this.cancelButton, Screen.hasShiftDown() ? text("favorite_missing.tooltip") :
                Component.translatable("gui.data_energistics.plan_tree.cancel.tooltip"));
        this.metricsLabel.setText(metrics(state, plan, summary));
        Component cpuStatistics = cpuStatistics(hasTrinityCpu);
        Component status;
        Component statusTooltip;
        Component cpuStats;
        Component cpuStatsTooltip;
        Component diagnostic;
        if (state.data_energistics$hasDiagnostic()) {
            status = cpuStatistics;
            statusTooltip = cpuStatistics;
            cpuStats = Component.translatable(TRANSLATION_PREFIX + "diagnostic", state.data_energistics$diagnostic());
            cpuStatsTooltip = cpuStats;
            diagnostic = state.data_energistics$diagnosticDetail();
        } else {
            status = TrinityCraftConfirmProgressText.status(state, plan, hasTrinityCpu);
            statusTooltip = plan == null ? TrinityCraftConfirmProgressText.tooltip(state) : status;
            cpuStats = cpuStatistics;
            cpuStatsTooltip = cpuStatistics;
            diagnostic = Component.translatable(TRANSLATION_PREFIX + "diagnostic.none");
        }
        this.statusLabel.setText(status);
        if (!Objects.equals(this.statusTooltip, statusTooltip)) {
            this.statusTooltip = statusTooltip;
            this.statusLabel.style(style -> style.tooltips(statusTooltip));
        }
        this.cpuButton.setText(cpuButtonText(hasTrinityCpu));
        this.cpuStatsLabel.setText(cpuStats);
        if (!Objects.equals(this.cpuStatsTooltip, cpuStatsTooltip)) {
            this.cpuStatsTooltip = cpuStatsTooltip;
            this.cpuStatsLabel.style(style -> style.tooltips(cpuStatsTooltip));
        }
        this.diagnosticLabel.setText(diagnostic);
        if (!Objects.equals(this.diagnosticTooltip, diagnostic)) {
            this.diagnosticTooltip = diagnostic;
            this.diagnosticLabel.style(style -> style.tooltips(diagnostic));
        }

        boolean planIsStartable = plan != null && !plan.isSimulation();
        this.cpuButton.setActive(hasTrinityCpu && planIsStartable && !this.menu.hasNoCPU());
        this.treeButton.setActive(hasTrinityCpu && session.data_energistics$isTreeReady());
        this.startButton.setActive(
                hasTrinityCpu && state.data_energistics$isPlanReady() && planIsStartable && !this.menu.hasNoCPU());
    }

    private static Component heading(TrinityCraftConfirmMenuState state,
                                     @Nullable CraftingPlanSummary plan) {
        var progress = state.data_energistics$planningProgress();
        boolean delegatedToAe2 = progress != null && progress.phase() == TrinityPlanningProgressPhase.DELEGATED_TO_AE2;
        Component family = state.data_energistics$isAe2FallbackEstimate() || delegatedToAe2 ?
                Component.literal("AE2") : Component.literal("Trinity");
        String feature;
        if (plan == null) {
            feature = "planning";
        } else if (state.data_energistics$isAe2FallbackEstimate() || delegatedToAe2) {
            feature = "fallback";
        } else if (state.data_energistics$hasDiagnostic()) {
            feature = "diagnostic";
        } else if (state.data_energistics$hasDynamicMaterialWarning()) {
            feature = "cycle";
        } else {
            feature = "standard";
        }
        Component featureText = Component.translatable(TRANSLATION_PREFIX + "feature." + feature);
        if (state.data_energistics$hasDiagnostic()) {
            return Component.translatable(TRANSLATION_PREFIX + "heading.diagnostic", family, featureText);
        }
        Component mode = Component.translatable(state.data_energistics$quantityMode() == CraftingQuantityMode.NET_NEW ?
                "gui.data_energistics.trinity_quantity.net_new" :
                "gui.data_energistics.trinity_quantity.final_total");
        return Component.translatable(
                TRANSLATION_PREFIX + "heading",
                family,
                mode,
                featureText);
    }

    private static Component metrics(TrinityCraftConfirmMenuState state,
                                     @Nullable CraftingPlanSummary plan,
                                     @Nullable TrinityCraftingCycleSummary summary) {
        if (plan == null) {
            return Component.translatable(TRANSLATION_PREFIX + "metrics.planning",
                    FormattingUtils.formatDuration(state.data_energistics$planningNanos()));
        }
        String bytes = summary == null ?
                FormattingUtils.format(plan.getUsedBytes()) :
                summary.exactBytes()
                        .map(CraftingDisplayAmount::text)
                        .orElseGet(() -> FormattingUtils.format(plan.getUsedBytes()));
        return Component.translatable(
                TRANSLATION_PREFIX + "metrics",
                bytes,
                FormattingUtils.formatDuration(state.data_energistics$planningNanos()));
    }

    private Component cpuButtonText(boolean hasTrinityCpu) {
        Component cpu;
        if (!hasTrinityCpu || this.menu.hasNoCPU()) {
            cpu = GuiText.NoCraftingCPUs.text();
        } else if (this.menu.cpuName == null) {
            cpu = GuiText.Automatic.text();
        } else {
            cpu = this.menu.cpuName;
        }
        return Component.translatable(TRANSLATION_PREFIX + "cpu", cpu);
    }

    private Component cpuStatistics(boolean hasTrinityCpu) {
        if (!hasTrinityCpu || this.menu.hasNoCPU() || this.menu.cpuName == null) {
            return Component.translatable(TRANSLATION_PREFIX + "cpu_stats", "N/A", "N/A");
        }
        return Component.translatable(
                TRANSLATION_PREFIX + "cpu_stats",
                FormattingUtils.format(this.menu.getCpuAvailableBytes()),
                FormattingUtils.format(this.menu.getCpuCoProcessors()));
    }

    private void refreshRevision(TrinityCraftConfirmMenuState state,
                                 @Nullable TrinityCraftingCycleSummary summary) {
        long revision = state.data_energistics$planRevision();
        if (revision != this.observedRevision || summary == null) {
            if (revision != this.observedRevision) this.materialTable.resetRevision();
            this.observedRevision = revision;
            this.hoveredCycleKey = null;
            this.selectedRelatedCycleIndex = 0;
        } else if (this.hoveredCycleKey != null) {
            int relatedCycleCount = summary.contributionsFor(this.hoveredCycleKey).size();
            if (relatedCycleCount == 0) {
                this.hoveredCycleKey = null;
                this.selectedRelatedCycleIndex = 0;
            } else if (this.selectedRelatedCycleIndex >= relatedCycleCount) {
                this.selectedRelatedCycleIndex = 0;
            }
        }
    }

    private void setHoveredCycleKey(@Nullable AEKey key) {
        TrinityCraftConfirmMenuState state = (TrinityCraftConfirmMenuState) this.menu;
        TrinityCraftingCycleSummary summary = state.data_energistics$cycleSummary();
        AEKey nextKey = summary == null || key == null || summary.contributionsFor(key).isEmpty() ? null : key;
        if (!Objects.equals(this.hoveredCycleKey, nextKey)) {
            this.hoveredCycleKey = nextKey;
            this.selectedRelatedCycleIndex = 0;
        }
    }

    @Override
    public int data_energistics$selectedCycleOrdinal(AEKey key) {
        setHoveredCycleKey(key);
        TrinityCraftingCycleSummary summary = ((TrinityCraftConfirmMenuState) this.menu)
                .data_energistics$cycleSummary();
        if (summary == null) {
            return 0;
        }
        var contributions = summary.contributionsFor(key);
        if (contributions.isEmpty()) {
            return 0;
        }
        if (this.selectedRelatedCycleIndex >= contributions.size()) {
            this.selectedRelatedCycleIndex = 0;
        }
        return contributions.get(this.selectedRelatedCycleIndex).displayOrdinal();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!refreshBeforeRender()) {
            return;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        CraftingPlanSummaryEntry hovered = this.materialTable.entryAt(mouseX, mouseY);
        setHoveredCycleKey(hovered == null ? null : hovered.getWhat());
        if (hovered != null) {
            renderMaterialTooltip(graphics, this.materialTable.tooltip(hovered), mouseX, mouseY);
        }
    }

    private void renderMaterialTooltip(GuiGraphics graphics,
                                       List<Component> lines,
                                       int mouseX,
                                       int mouseY) {
        int maxWidth = Math.max(40, graphics.guiWidth() / 2 - 40);
        ObjectArrayList<FormattedCharSequence> wrapped = new ObjectArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            var line = lines.get(index).copy();
            if (index == 0) {
                line.withStyle(ChatFormatting.WHITE);
            } else if (line.getStyle().getColor() == null) {
                line.withStyle(ChatFormatting.GRAY);
            }
            wrapped.addAll(ComponentRenderUtils.wrapComponents(line, maxWidth, this.font));
        }
        graphics.renderTooltip(this.font, wrapped, mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX,
                                double mouseY,
                                int button,
                                double dragX,
                                double dragY) {
        if (this.modularUI.getWidget().mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.modularUI.getDragHandler().isDragging()) {
            this.modularUI.getWidget().mouseReleased(mouseX, mouseY, button);
            setDragging(false);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean data_energistics$cycleRelatedPage(int direction) {
        TrinityCraftingCycleSummary summary = ((TrinityCraftConfirmMenuState) this.menu)
                .data_energistics$cycleSummary();
        AEKey hoveredKey = this.hoveredCycleKey;
        if (summary != null && hoveredKey != null) {
            int cycleCount = summary.contributionsFor(hoveredKey).size();
            if (cycleCount > 1) {
                this.selectedRelatedCycleIndex = Math.floorMod(this.selectedRelatedCycleIndex + direction, cycleCount);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (!this.modularUI.isRemoved() && this.startButton.isActive()) {
                this.menu.startJob();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE ||
                this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            this.menu.goBack();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Nullable
    public StackWithBounds getStackUnderMouse(double mouseX, double mouseY) {
        return this.modularUI.isRemoved() ? null : this.materialTable.stackAt(mouseX, mouseY);
    }

    @Override
    public @Nullable StackWithBounds dataEnergistics$getGenericStackUnderMouse(double mouseX, double mouseY) {
        return getStackUnderMouse(mouseX, mouseY);
    }

    /** Returns the current on-screen GUI rectangle for recipe-viewer display bounds. */
    public Rect2i panelBounds() {
        return new Rect2i(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {}

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void onClose() {
        this.menu.goBack();
    }

    @Override
    public void removed() {
        this.modularUI.onRemoved();
        super.removed();
    }

    private static Component text(String suffix) {
        return Component.translatable(TRANSLATION_PREFIX + suffix);
    }
}
