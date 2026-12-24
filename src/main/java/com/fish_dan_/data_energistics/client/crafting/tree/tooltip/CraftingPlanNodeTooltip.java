package com.fish_dan_.data_energistics.client.crafting.tree.tooltip;

import com.fish_dan_.data_energistics.client.crafting.confirm.presentation.TrinityCraftConfirmCyclePalette;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CraftingPlanGraphRenderer;
import com.fish_dan_.data_energistics.client.crafting.tree.render.CraftingPlanReturnAmounts;
import com.fish_dan_.data_energistics.common.crafting.display.CraftingDisplayAmount;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.ReferencePort;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanGraphLayout.PlacedNode;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Cycle;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Role;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;
import com.fish_dan_.data_energistics.utils.FormattingUtils;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMappings;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEKey;
import appeng.core.localization.GuiText;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Locale;

/** Native confirmation-style hover details, scoped to the hovered node and its selected related cycle. */
public final class CraftingPlanNodeTooltip {

    private static final String CYCLE_TEXT = "gui.data_energistics.trinity_planning.cycle.";
    private final CraftingPlanGraph graph;
    private final Int2ObjectMap<CraftingPlanReturnAmounts.Summary> returned;
    private @Nullable PlacedNode hovered;
    private @Nullable ReferencePort hoveredPort;
    private ObjectList<Cycle> related = ObjectList.of();
    private ObjectList<Component> details = ObjectList.of();
    private int selectedCycle;

    public CraftingPlanNodeTooltip(CraftingPlanGraph graph) {
        this.graph = graph;
        this.returned = CraftingPlanReturnAmounts.collect(graph.edges());
    }

    public void render(GuiGraphics graphics, Font font, PlacedNode node, @Nullable ReferencePort port, int mouseX, int mouseY) {
        if (this.hovered != node || this.hoveredPort != port) {
            this.hovered = node;
            this.hoveredPort = port;
            int relatedId = port == null ? node.id() : port.materialId();
            this.related = this.graph.cycles().stream().filter(cycle -> cycle.nodeIds().contains(relatedId))
                    .sorted(Comparator.comparingInt(Cycle::ordinal)).collect(ObjectArrayList.toList());
            this.selectedCycle = 0;
            this.details = details(node);
        }
        ObjectList<Component> lines = new ObjectArrayList<>(AEKeyRendering.getTooltip(hoveredKey(node)));
        lines.addAll(this.details);
        int maxWidth = Math.max(40, graphics.guiWidth() / 2 - 40);
        ObjectList<FormattedCharSequence> wrapped = new ObjectArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            MutableComponent line = lines.get(index).copy();
            if (index == 0) line.withStyle(ChatFormatting.WHITE);
            else if (line.getStyle().getColor() == null) line.withStyle(ChatFormatting.GRAY);
            wrapped.addAll(ComponentRenderUtils.wrapComponents(line, maxWidth, font));
        }
        graphics.renderTooltip(font, wrapped, mouseX, mouseY);
    }

    public void hide() {
        this.hovered = null;
        this.hoveredPort = null;
        this.related = ObjectList.of();
        this.details = ObjectList.of();
    }

    public boolean cycleRelatedPage(int direction) {
        if (this.hovered == null || this.related.size() <= 1) return false;
        this.selectedCycle = Math.floorMod(this.selectedCycle + direction, this.related.size());
        this.details = details(this.hovered);
        return true;
    }

    private AEKey hoveredKey(PlacedNode node) {
        return this.hoveredPort == null ? CraftingPlanGraphRenderer.key(node) : ((Material) this.graph.node(this.hoveredPort.materialId())).key();
    }

    private ObjectList<Component> details(PlacedNode node) {
        ObjectList<Component> lines = new ObjectArrayList<>();
        var target = this.hoveredPort == null ? node.viewNode().sourceNode() : this.graph.node(this.hoveredPort.materialId());
        if (this.hoveredPort != null) {
            // A slot may represent multiple roles. Keep the individual server quantities and edge IDs.
            for (var edge : this.graph.edges()) {
                if (this.hoveredPort.originalEdgeIds().contains(edge.id())) {
                    lines.add(text("matrix_edge", text("role." + edge.role().name().toLowerCase(Locale.ROOT)), edge.amount().text(), "#" + edge.id()));
                }
            }
        }
        if (target instanceof Material material) {
            var returned = this.returned.get(material.id());
            if (returned != null) lines.add(returned.label());
            if (material.stored().signum() > 0) lines.add(GuiText.FromStorage.text(material.stored().text()));
            if (material.missing().signum() > 0) lines.add(GuiText.Missing.text(material.missing().text()));
            if (material.crafting().signum() > 0) lines.add(GuiText.ToCraft.text(material.crafting().text()));
            if (material.stored().signum() > 0) {
                String percentage = material.inventoryUsageBasisPoints() == 0 ? "<0.01%" : BigDecimal.valueOf(material.inventoryUsageBasisPoints(), 2).stripTrailingZeros().toPlainString() + "%";
                lines.add(cycleText("inventory_usage", percentage).withStyle(ChatFormatting.GRAY));
            }
            if (material.missing().signum() > 0) {
                lines.add(cycleText("shortage_required", material.required().text()).withStyle(ChatFormatting.RED));
                lines.add(cycleText("shortage_available", material.stored().text()).withStyle(ChatFormatting.RED));
                lines.add(cycleText("shortage_missing", material.missing().text()).withStyle(ChatFormatting.RED));
            }
            if (material.unresolved().signum() > 0) {
                lines.add(cycleText("unresolved_demand", material.unresolved().text()).withStyle(ChatFormatting.YELLOW));
            }
        }
        if (target instanceof Process process) {
            lines.add(text("process_details", process.stageIndex(), process.variantOrdinal()).withStyle(ChatFormatting.GRAY));
            lines.add(text("executions", process.executions().text()).withStyle(ChatFormatting.GRAY));
            for (var edge : this.graph.edges()) {
                if (edge.source() != process.id() && edge.target() != process.id()) continue;
                int materialId = edge.source() == process.id() ? edge.target() : edge.source();
                Material material = (Material) this.graph.node(materialId);
                lines.add(text("edge_details", text("role." + edge.role().name().toLowerCase(Locale.ROOT)),
                        material.key().getDisplayName(), edge.amount().text()).withStyle(ChatFormatting.GRAY));
            }
        }
        if (!this.related.isEmpty()) appendCycle(lines, node, this.related.get(this.selectedCycle));
        return FastUtilCollections.immutableList(lines);
    }

    private void appendCycle(ObjectList<Component> lines, PlacedNode node, Cycle cycle) {
        lines.add(cycleText("current_related", this.selectedCycle + 1, this.related.size(), cycle.ordinal())
                .withStyle(style -> style.withColor(TrinityCraftConfirmCyclePalette.rgb(cycle.ordinal()))));
        if (this.related.size() > 1) {
            lines.add(cycleText("switch_hint", SyncedKeyMappings.PAGE_PREV.getTranslatedKeyMessage(),
                    SyncedKeyMappings.PAGE_NEXT.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
        }
        var key = hoveredKey(node);
        boolean input = false;
        boolean output = false;
        for (var edge : this.graph.edges()) {
            if (edge.role() == Role.DIAGNOSTIC) continue;
            int materialId = edge.role() == Role.INPUT ? edge.target() : edge.source();
            int processId = edge.role() == Role.INPUT ? edge.source() : edge.target();
            if (((Material) this.graph.node(materialId)).key().equals(key) && ((Process) this.graph.node(processId)).cycleIds().contains(cycle.id())) {
                if (edge.role() == Role.INPUT) input = true;
                else output = true;
            }
        }
        if (input || output) lines.add(cycleText(input && output ? "role_input_output" : input ? "role_input" : "role_output")
                .withStyle(ChatFormatting.GRAY));
        CraftingDisplayAmount seed = cycle.minimumSeed().getOrDefault(key, CraftingDisplayAmount.ZERO);
        CraftingDisplayAmount net = cycle.netChange().getOrDefault(key, CraftingDisplayAmount.ZERO);
        if (seed.signum() > 0) lines.add(cycleText("minimum_seed", seed.text()).withStyle(ChatFormatting.GRAY));
        if (net.signum() != 0) {
            lines.add(cycleText(net.signum() < 0 ? "net_consumed" : "net_produced", net.absoluteText())
                    .withStyle(ChatFormatting.GRAY));
        } else if (input && output) {
            lines.add(cycleText("reused").withStyle(ChatFormatting.GRAY));
        }
        lines.add(cycleText("repetitions", cycle.repetitions().text()).withStyle(ChatFormatting.GRAY));
        lines.add(cycleText("stage_count", FormattingUtils.format(cycle.stageOrder().size())).withStyle(ChatFormatting.GRAY));
    }

    private static MutableComponent cycleText(String suffix, Object... arguments) {
        return Component.translatable(CYCLE_TEXT + suffix, arguments);
    }

    private static MutableComponent text(String suffix, Object... arguments) {
        return Component.translatable("gui.data_energistics.plan_tree." + suffix, arguments);
    }
}
