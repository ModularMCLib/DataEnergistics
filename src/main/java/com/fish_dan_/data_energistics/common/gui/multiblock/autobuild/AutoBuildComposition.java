package com.fish_dan_.data_energistics.common.gui.multiblock.autobuild;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.common.gui.multiblock.preview.StructurePreviewUi;
import com.fish_dan_.data_energistics.common.multiblock.preview.material.PreviewMaterial;
import com.fish_dan_.data_energistics.common.multiblock.preview.model.PreviewVisibleLayer;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Host-neutral composition of one multiblock preview, its material viewport, layer rail, and adjustment controls.
 */
@ApiStatus.Internal
public final class AutoBuildComposition {

    private final StructurePreviewUi preview;
    private final Elements elements;
    private final AutoBuildMaterialGrid materialGrid;
    private final AutoBuildAdjustmentRail adjustmentRail;

    /** Mounts one template on its UI thread. Only the recipe viewer exposes materials as inputs. */
    public AutoBuildComposition(StructurePreviewUi preview, UIElement root, IngredientIO materialRole) {
        this.preview = preview;
        this.elements = Elements.bind(root);
        bindThumb(this.elements.layerScroller());
        bindThumb(this.elements.materialScroller());

        addBefore(
                this.elements.previewMount(),
                this.preview.panel(),
                this.elements.layerScroller(),
                "structure preview");
        this.preview.panel().useAuthoredComposition(true);

        this.materialGrid = new AutoBuildMaterialGrid(
                "build_material_grid",
                FormattingUtils::format,
                materialRole,
                this.elements.materialScroller());
        addBefore(
                this.elements.materialsMount(),
                this.materialGrid,
                this.elements.materialScroller(),
                "material grid");

        this.elements.layerScroller().setRange(0.0F, 1.0F).setOnValueChanged(this::selectLayer);
        this.adjustmentRail = new AutoBuildAdjustmentRail(this.elements.adjustmentControls());
        Component context = Component.translatable("screen.data_energistics.trinity_data_core.auto_build.adjustment.context");
        setAdjustmentHeadings(context, Component.translatable("screen.data_energistics.trinity_data_core.auto_build.adjustment.value"));
        setAdjustmentTooltips(context,
                label -> Component.translatable("screen.data_energistics.multiblock_preview.previous", label),
                label -> Component.translatable("screen.data_energistics.multiblock_preview.next", label));
    }

    /**
     * Returns the root that owns the authored controls and runtime preview children.
     */
    public UIElement root() {
        return this.elements.root();
    }

    /**
     * Returns the single preview whose lifecycle remains owned by this composition.
     */
    public StructurePreviewUi preview() {
        return this.preview;
    }

    /**
     * Binds host-specific structure navigation callbacks without exposing the internal control tree.
     */
    public void bindStructureActions(StructureActions actions) {
        configureButton(this.elements.structureControls().previous(), actions.previous());
        configureButton(this.elements.structureControls().next(), actions.next());
    }

    /**
     * Localizes the editor-authored adjustment headings while leaving their geometry host-defined.
     */
    private void setAdjustmentHeadings(Component adjustmentContext,
                                       Component adjustmentValue) {
        this.elements.adjustmentControls().contextTitle().setText(adjustmentContext);
        this.elements.adjustmentControls().valueTitle().setText(adjustmentValue);
    }

    /**
     * Replaces the current structure name shown by the authored navigation rail.
     */
    public void setStructureTitle(Component title) {
        this.elements.structureControls().title().setText(title);
    }

    /**
     * Replaces the fixed virtual material viewport without changing its element count.
     */
    public void setMaterials(List<PreviewMaterial> materials) {
        this.materialGrid.setMaterials(materials);
    }

    /**
     * Rebinds the authored layer scrollbar to the current preview snapshot.
     */
    public void refreshLayers() {
        var scroller = this.elements.layerScroller();
        int layers = this.preview.session().snapshot().layers().size();
        var visible = this.preview.session().viewState().visibleLayer();
        int index = visible instanceof PreviewVisibleLayer.LogicalLayer layer ? layer.layerIndex() + 1 : 0;
        scroller.scrollerStyle(style -> style.scrollDelta(layers == 0 ? 1.0F : 1.0F / layers));
        scroller.setNormalizedValue(layers == 0 ? 0.0F : (float) index / layers, false);
        scroller.selfAndAllChildren().forEach(element -> element.setAllowHitTest(layers > 0));
    }

    private void selectLayer(float value) {
        int layers = this.preview.session().snapshot().layers().size();
        if (layers == 0) return;
        int index = Math.round(value * layers);
        if (index == 0) this.preview.panel().showAllLayers();
        else this.preview.panel().showLayer(index - 1);
    }

    /**
     * Replaces the ordered adjustment registry and retains the stable key when it remains available.
     */
    public void setAdjustments(List<Adjustment> adjustments, @Nullable String retainedStableKey) {
        this.adjustmentRail.setAdjustments(adjustments, retainedStableKey);
    }

    /**
     * Returns the selected adjustment's stable key, or {@code null} when no adjustment is registered.
     */
    @Nullable
    public String activeAdjustmentKey() {
        return this.adjustmentRail.activeStableKey();
    }

    /**
     * Supplies localized directional tooltips used by the adjustment rail.
     */
    private void setAdjustmentTooltips(Component contextLabel,
                                       UnaryOperator<Component> previous,
                                       UnaryOperator<Component> next) {
        this.adjustmentRail.setTooltipFactories(contextLabel, previous, next);
    }

    /** Updates the structure-navigation tooltips. */
    public void setStructureTooltips(Component previousStructure,
                                     Component nextStructure) {
        setTooltip(this.elements.structureControls().previous(), previousStructure);
        setTooltip(this.elements.structureControls().next(), nextStructure);
    }

    private static void configureButton(Button button, Runnable action) {
        button.setText(Component.empty());
        button.setOnClick(event -> action.run());
    }

    static void setTooltip(Button button, Component tooltip) {
        button.text.style(style -> style.tooltips(tooltip));
        button.style(style -> style.tooltips(tooltip));
    }

    private static void addBefore(UIElement parent,
                                  UIElement element,
                                  UIElement followingSibling,
                                  String description) {
        if (followingSibling.getParent() != parent) {
            throw new IllegalStateException("Editor-authored " + description + " scrollbar belongs to another panel");
        }
        int index = parent.getChildren().indexOf(followingSibling);
        if (index < 0) {
            throw new IllegalStateException("Editor-authored " + description + " scrollbar is missing");
        }
        parent.addChildAt(element, index);
    }

    /** Keep LDLib2's travel distance aligned with the LSS thumb after layout or a style reload. */
    private static void bindThumb(Scroller scroller) {
        var track = scroller.scrollBar.getParent();
        if (track == null || track.getParent() != scroller.scrollContainer) {
            throw new IllegalStateException("Authored scroller thumb is detached from its track");
        }
        scroller.addClass("trinity-build-scroller");
        track.addEventListener(UIEvents.LAYOUT_CHANGED, ignored -> updateThumb(scroller, track));
        scroller.scrollBar.addEventListener(UIEvents.LAYOUT_CHANGED, ignored -> updateThumb(scroller, track));
        updateThumb(scroller, track);
    }

    private static void updateThumb(Scroller scroller, UIElement track) {
        boolean vertical = scroller instanceof Scroller.Vertical;
        float thumb = vertical ? scroller.scrollBar.getSizeHeight() : scroller.scrollBar.getSizeWidth();
        float length = vertical ? track.getContentHeight() : track.getContentWidth();
        if (thumb <= 0 || length <= 0) return;
        float percentage = Math.min(100.0F, thumb * 100.0F / length);
        if (Math.abs(scroller.getScrollerStyle().scrollBarSize() - percentage) > 0.0001F) {
            scroller.setScrollBarSize(percentage);
        }
    }

    /**
     * Host callbacks for the controls whose business meaning is not part of the generic composition.
     */
    public record StructureActions(Runnable previous,
                                   Runnable next) {}

    /**
     * One stable adjustment entry whose operations own their host-specific selection updates.
     */
    public record Adjustment(String stableKey,
                             Supplier<Component> label,
                             Supplier<Component> value,
                             Runnable previous,
                             Runnable next,
                             BooleanSupplier adjustable) {}

    /**
     * All host-authored elements consumed by one composition.
     */
    private record Elements(UIElement root,
                            UIElement previewMount,
                            Scroller.Horizontal layerScroller,
                            UIElement materialsMount,
                            Scroller.Vertical materialScroller,
                            StructureControls structureControls,
                            AdjustmentControls adjustmentControls) {

        private static Elements bind(UIElement root) {
            return new Elements(root,
                    DEUiResources.require(root, "build_preview_mount", UIElement.class),
                    DEUiResources.require(root, "build_layers", Scroller.Horizontal.class),
                    DEUiResources.require(root, "build_materials", UIElement.class),
                    DEUiResources.require(root, "build_material_scroll", Scroller.Vertical.class),
                    new StructureControls(
                            DEUiResources.require(root, "build_structure_previous", Button.class),
                            DEUiResources.require(root, "build_structure_title", Label.class),
                            DEUiResources.require(root, "build_structure_next", Button.class)),
                    new AdjustmentControls(
                            DEUiResources.require(root, "build_context_previous", Button.class),
                            DEUiResources.require(root, "build_context_title", Label.class),
                            DEUiResources.require(root, "build_context_value", Label.class),
                            DEUiResources.require(root, "build_context_next", Button.class),
                            DEUiResources.require(root, "build_value_previous", Button.class),
                            DEUiResources.require(root, "build_value_title", Label.class),
                            DEUiResources.require(root, "build_value", Label.class),
                            DEUiResources.require(root, "build_value_next", Button.class)));
        }
    }

    /**
     * Structure navigation elements authored by the host layout.
     */
    private record StructureControls(Button previous,
                                     Label title,
                                     Button next) {}

    /**
     * Adjustment-context and current-value elements authored by the host layout.
     */
    public record AdjustmentControls(Button previousContext,
                                     Label contextTitle,
                                     Label contextValue,
                                     Button nextContext,
                                     Button previousValue,
                                     Label valueTitle,
                                     Label valueValue,
                                     Button nextValue) {}
}
