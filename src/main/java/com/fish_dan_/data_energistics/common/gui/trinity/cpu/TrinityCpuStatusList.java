package com.fish_dan_.data_energistics.common.gui.trinity.cpu;

import com.fish_dan_.data_energistics.common.crafting.trinity.status.TrinityCpuListStatus;
import com.fish_dan_.data_energistics.common.crafting.trinity.status.TrinityCpuStatus;
import com.fish_dan_.data_energistics.common.crafting.trinity.status.TrinityCpuStatus.CurrentJob;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.BindableUIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;

import appeng.api.client.AEKeyRendering;
import appeng.api.config.CpuSelectionMode;
import appeng.api.stacks.AEKey;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

/**
 * DataEnergistics-owned LDLib2 CPU list. The component emits only stable Trinity CPU numbers on activation.
 */
@LDLRegister(
             name = "data_energistics:trinity_cpu_status_list",
             group = "data_energistics",
             registry = "ldlib2:ui_element")
public final class TrinityCpuStatusList extends BindableUIElement<TrinityCpuListStatus> {

    public static final int ROW_WIDTH = 67;
    public static final int ROW_HEIGHT = 22;
    public static final int VISIBLE_ROW_COUNT = 6;
    public static final String ELEMENT_ID = "trinity_data_core_cpu_entries";
    public static final String SCROLLER_ID = "trinity_data_core_cpu_list";

    static final int ROW_STRIDE = ROW_HEIGHT + 1;
    private static final float TARGET_RENDER_SCALE = 0.666F;
    private static final float TARGET_RENDER_DEPTH = 0.0F;
    private static final String UNLIMITED_KEY = "gui.data_energistics.trinity.unlimited";

    private final UIElement rows;
    private Scroller.@Nullable Vertical scrollbar;
    private TrinityCpuListStatus value = TrinityCpuListStatus.EMPTY;
    private IntConsumer cpuSelection = ignored -> {};
    private int firstVisibleIndex;
    private boolean overflowing;

    /**
     * Public no-argument constructor required by the LDLib2 UI element registry.
     */
    public TrinityCpuStatusList() {
        setId(ELEMENT_ID);

        this.rows = new UIElement();
        this.rows.setId("trinity_data_core_cpu_rows");
        addChild(this.rows);
        addEventListener(UIEvents.MOUSE_WHEEL, this::onMouseWheel);
        internalSetup();
    }

    /**
     * Binds the editor-authored scrollbar without replacing its layout or textures.
     */
    public TrinityCpuStatusList bindScrollbar(Scroller.Vertical scrollbar) {
        if (this.scrollbar != null) {
            throw new IllegalStateException("Trinity CPU list already has an editor-authored scrollbar");
        }
        this.scrollbar = scrollbar;
        scrollbar.setRange(0.0F, 1.0F);
        scrollbar.setOnValueChanged(ignored -> refreshVisibleRowsFromScrollbar());
        scrollbar.scrollContainer.addEventListener(UIEvents.LAYOUT_CHANGED, ignored -> updateScrollbar());
        updateScrollbar();
        rebuildVisibleRows();
        return this;
    }

    /**
     * Installs the client action boundary used later by the menu's packet sender.
     */
    public TrinityCpuStatusList setOnCpuSelected(IntConsumer cpuSelection) {
        if (cpuSelection == null) {
            throw new IllegalArgumentException("Trinity CPU selection callback is required");
        }
        this.cpuSelection = cpuSelection;
        return this;
    }

    /**
     * Activates a currently visible logical CPU by stable number.
     *
     * @return false when the number no longer belongs to the latest synchronized snapshot
     */
    public boolean activateCpu(int cpuNumber) {
        for (TrinityCpuStatus cpu : this.value.cpus()) {
            if (cpu.number() == cpuNumber) {
                this.cpuSelection.accept(cpuNumber);
                return true;
            }
        }
        return false;
    }

    @Override
    public TrinityCpuListStatus getValue() {
        return this.value;
    }

    @Override
    public TrinityCpuStatusList setValue(@Nullable TrinityCpuListStatus value, boolean notify) {
        TrinityCpuListStatus next = value == null ? TrinityCpuListStatus.EMPTY : value;
        if (this.value.equals(next)) {
            return this;
        }
        this.value = next;
        this.firstVisibleIndex = Math.min(this.firstVisibleIndex, maxFirstVisibleIndex());
        updateScrollbar();
        rebuildVisibleRows();
        if (notify) {
            notifyListeners();
        }
        return this;
    }

    private void onMouseWheel(UIEvent event) {
        if (!this.overflowing || this.scrollbar == null || event.deltaY == 0.0F) {
            return;
        }
        this.scrollbar.scrollByWheel(event.deltaY);
        event.stopPropagation();
    }

    private void refreshVisibleRowsFromScrollbar() {
        if (this.scrollbar == null) {
            return;
        }
        int maxFirstVisibleIndex = maxFirstVisibleIndex();
        this.firstVisibleIndex = maxFirstVisibleIndex == 0 ?
                0 : Math.round(this.scrollbar.getNormalizedValue() * maxFirstVisibleIndex);
        rebuildVisibleRows();
    }

    private void rebuildVisibleRows() {
        this.rows.clearAllChildren();
        ObjectList<TrinityCpuStatus> cpus = this.value.cpus();
        int end = Math.min(cpus.size(), this.firstVisibleIndex + VISIBLE_ROW_COUNT);
        for (int index = this.firstVisibleIndex; index < end; index++) {
            Button row = createRow(cpus.get(index));
            int rowTop = (index - this.firstVisibleIndex) * ROW_STRIDE;
            row.layout(layout -> layout.top(rowTop));
            this.rows.addChild(row);
        }
    }

    private void updateScrollbar() {
        if (this.scrollbar == null) {
            return;
        }
        int maxFirstVisibleIndex = maxFirstVisibleIndex();
        this.overflowing = maxFirstVisibleIndex > 0;
        this.firstVisibleIndex = Math.min(this.firstVisibleIndex, maxFirstVisibleIndex);

        float normalizedValue = maxFirstVisibleIndex == 0 ?
                0.0F : (float) this.firstVisibleIndex / maxFirstVisibleIndex;
        float scrollDelta = maxFirstVisibleIndex == 0 ? 1.0F : 1.0F / maxFirstVisibleIndex;

        this.scrollbar.scrollerStyle(style -> style.scrollDelta(scrollDelta));
        this.scrollbar.setNormalizedValue(normalizedValue, false);
        this.scrollbar.setDisplay(true);
        this.scrollbar.setActive(true);
        this.scrollbar.selfAndAllChildren()
                .forEach(element -> element.setAllowHitTest(true));
    }

    private int maxFirstVisibleIndex() {
        return Math.max(0, this.value.cpus().size() - VISIBLE_ROW_COUNT);
    }

    private Button createRow(TrinityCpuStatus cpu) {
        Button row = new Button();
        row.setId("trinity_cpu_status_" + cpu.number());
        row.noText();
        row.addClass("trinity-cpu-row");
        row.setOnClick(event -> activateCpu(cpu.number()));
        row.addChild(label(cpu, "name", displayName(cpu)));
        if (cpu.busy()) {
            addBusyDetails(row, cpu);
        } else {
            addIdleDetails(row, cpu);
        }
        row.addEventListener(UIEvents.HOVER_TOOLTIPS, event -> event.hoverTooltips = new HoverTooltips(tooltip(cpu), null, null, null));
        return row;
    }

    private static void addIdleDetails(Button row, TrinityCpuStatus cpu) {
        if (cpu.coProcessors() > 0) {
            row.addChildren(
                    statusIcon(cpu, "processor", "processor"),
                    label(cpu, "processor_count", formatCoProcessors(cpu.coProcessors())));
        }
        row.addChildren(
                statusIcon(cpu, "storage", "storage"),
                label(cpu, "storage_amount", formatStorage(cpu.storage())));
        switch (cpu.mode()) {
            case PLAYER_ONLY -> row.addChild(statusIcon(cpu, "mode", "terminal"));
            case MACHINE_ONLY -> row.addChild(statusIcon(cpu, "mode", "machine"));
            case ANY -> {}
        }
    }

    private static void addBusyDetails(Button row, TrinityCpuStatus cpu) {
        CurrentJob job = cpu.currentJob();
        if (job == null) {
            throw new IllegalArgumentException("Busy Trinity CPU row requires a crafting target");
        }
        row.addChildren(
                statusIcon(cpu, "craft", "craft"),
                label(cpu, "craft_amount", Component.literal(job.amount())),
                targetIcon(cpu, job),
                progressBar(cpu),
                taskOverlay(cpu));
    }

    private static Label label(TrinityCpuStatus cpu, String part, Component text) {
        Label label = new Label();
        label.setId(rowPartId(cpu, part));
        label.addClasses("trinity-cpu-text", "trinity-cpu-" + part);
        label.setText(text);
        label.setAllowHitTest(false);
        return label;
    }

    private static UIElement statusIcon(TrinityCpuStatus cpu, String part, String type) {
        UIElement icon = new UIElement();
        icon.setId(rowPartId(cpu, part + "_icon"));
        icon.setAllowHitTest(false);
        icon.addClasses("trinity-cpu-icon", "trinity-cpu-icon-" + type);
        return icon;
    }

    private static UIElement targetIcon(TrinityCpuStatus cpu, CurrentJob currentJob) {
        CpuTargetIcon icon = new CpuTargetIcon(currentJob.what());
        icon.setId(rowPartId(cpu, "target_icon"));
        icon.addClass("trinity-cpu-target");
        return icon;
    }

    private static UIElement progressBar(TrinityCpuStatus cpu) {
        UIElement fill = new UIElement();
        fill.setId(rowPartId(cpu, "progress"));
        fill.setAllowHitTest(false);
        fill.addClass("trinity-cpu-progress");
        fill.layout(layout -> layout.width(TrinityCpuListGeometry.progressWidth(cpu.progress())));
        return fill;
    }

    private static UIElement taskOverlay(TrinityCpuStatus cpu) {
        UIElement overlay = new UIElement();
        overlay.setId(rowPartId(cpu, "task_overlay"));
        overlay.setAllowHitTest(false);
        overlay.addClass("trinity-cpu-overlay");
        return overlay;
    }

    private static ObjectList<Component> tooltip(TrinityCpuStatus cpu) {
        ObjectList<Component> lines = new ObjectArrayList<>();
        lines.add(displayName(cpu));
        if (cpu.coProcessors() > 0) {
            String key = cpu.coProcessors() == 1 ?
                    "gui.tooltips.ae2.CpuStatusCoProcessor" :
                    "gui.tooltips.ae2.CpuStatusCoProcessors";
            lines.add(Component.translatable(key, formatCoProcessors(cpu.coProcessors()))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(
                "gui.tooltips.ae2.CpuStatusStorage",
                formatStorage(cpu.storage()))
                .withStyle(ChatFormatting.GRAY));
        if (cpu.mode() != CpuSelectionMode.ANY) {
            lines.add(modeText(cpu.mode()).copy().withStyle(ChatFormatting.GRAY));
        }

        CurrentJob job = cpu.currentJob();
        if (job != null) {
            lines.add(Component.translatable(
                    "gui.tooltips.ae2.CpuStatusCrafting",
                    job.amount())
                    .append(" ")
                    .append(job.what().getDisplayName()));
            lines.add(Component.translatable(
                    "gui.tooltips.ae2.CpuStatusCraftedIn",
                    Math.round(cpu.progress() * 100.0F) + "%",
                    formatElapsed(cpu.elapsedTimeNanos())).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Component displayName(TrinityCpuStatus cpu) {
        return cpu.name() != null ? cpu.name() :
                Component.translatable("gui.ae2.CPUs").append(" #").append(Integer.toString(cpu.number()));
    }

    private static Component modeText(CpuSelectionMode mode) {
        return Component.translatable(switch (mode) {
            case ANY -> "gui.tooltips.ae2.CpuSelectionModeAny";
            case PLAYER_ONLY -> "gui.tooltips.ae2.CpuSelectionModePlayersOnly";
            case MACHINE_ONLY -> "gui.tooltips.ae2.CpuSelectionModeAutomationOnly";
        });
    }

    private static Component formatStorage(long storage) {
        if (storage == Long.MAX_VALUE) {
            return Component.translatable(UNLIMITED_KEY);
        }
        return Component.literal(FormattingUtils.format(storage));
    }

    private static Component formatCoProcessors(int coProcessors) {
        return coProcessors == Integer.MAX_VALUE ?
                Component.translatable(UNLIMITED_KEY) :
                Component.literal(FormattingUtils.format(coProcessors));
    }

    private static Component formatElapsed(long elapsedTimeNanos) {
        long seconds = TimeUnit.NANOSECONDS.toSeconds(elapsedTimeNanos);
        long days = seconds / 86_400L;
        long hours = seconds % 86_400L / 3_600L;
        long minutes = seconds % 3_600L / 60L;
        long remainingSeconds = seconds % 60L;
        if (days > 0L) {
            return Component.translatable("gui.data_energistics.trinity.duration.days_hours", days, hours);
        }
        if (hours > 0L) {
            return Component.translatable("gui.data_energistics.trinity.duration.hours_minutes", hours, minutes);
        }
        if (minutes > 0L) {
            return Component.translatable(
                    "gui.data_energistics.trinity.duration.minutes_seconds",
                    minutes,
                    remainingSeconds);
        }
        return Component.translatable("gui.data_energistics.trinity.duration.seconds", remainingSeconds);
    }

    private static String rowPartId(TrinityCpuStatus cpu, String part) {
        return "trinity_cpu_status_" + cpu.number() + "_" + part;
    }

    /**
     * Draws one synchronized crafting target through AE2's public key-rendering registry.
     */
    private static final class CpuTargetIcon extends UIElement {

        private final AEKey target;

        private CpuTargetIcon(AEKey target) {
            this.target = target;
            setAllowHitTest(false);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawBackgroundAdditional(GUIContext guiContext) {
            guiContext.graphics.flush();
            guiContext.pose.pushPose();
            guiContext.pose.translate(getContentX(), getContentY(), TARGET_RENDER_DEPTH);
            guiContext.pose.scale(TARGET_RENDER_SCALE, TARGET_RENDER_SCALE, 1.0F);
            AEKeyRendering.drawInGui(guiContext.mc, guiContext.graphics, 0, 0, this.target);
            guiContext.pose.popPose();
        }
    }
}
