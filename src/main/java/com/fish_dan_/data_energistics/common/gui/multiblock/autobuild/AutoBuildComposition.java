package com.fish_dan_.data_energistics.common.gui.multiblock.autobuild;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.common.gui.multiblock.preview.StructurePreviewPanel;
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
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Host-neutral composition of one multiblock preview, its material viewport, layer rail, and adjustment controls.
 */
@ApiStatus.Internal
public final class AutoBuildComposition {

    private final StructurePreviewPanel preview;
    private final Scroller.Horizontal layerScroller;
    private final Button previousStructure;
    private final Button nextStructure;
    private final Label structureTitle;
    private final AutoBuildMaterialGrid materialGrid;
    private final AutoBuildAdjustmentRail adjustmentRail;

    /** Mounts one template on its UI thread. Only the recipe viewer exposes materials as inputs. */
    public AutoBuildComposition(StructurePreviewPanel preview, UIElement root, IngredientIO materialRole) {
        this.preview = preview;
        UIElement previewMount = DEUiResources.require(root, "build_preview_mount", UIElement.class);
        UIElement materials = DEUiResources.require(root, "build_materials", UIElement.class);
        this.layerScroller = DEUiResources.require(previewMount, "build_layers", Scroller.Horizontal.class);
        var materialScroller = DEUiResources.require(materials, "build_material_scroll", Scroller.Vertical.class);
        this.previousStructure = DEUiResources.require(root, "build_structure_previous", Button.class);
        this.nextStructure = DEUiResources.require(root, "build_structure_next", Button.class);
        this.structureTitle = DEUiResources.require(root, "build_structure_title", Label.class);
        this.adjustmentRail = new AutoBuildAdjustmentRail(root);

        bindThumb(this.layerScroller);
        bindThumb(materialScroller);
        addBefore(previewMount, preview, this.layerScroller, "structure preview");
        preview.useAuthoredComposition(true);
        this.materialGrid = new AutoBuildMaterialGrid("build_material_grid", FormattingUtils::format, materialRole, materialScroller);
        addBefore(materials, this.materialGrid, materialScroller, "material grid");
        this.layerScroller.setRange(0.0F, 1.0F).setOnValueChanged(this::selectLayer);
    }

    /** Binds the previous and next buttons to the host's relative structure selection. */
    public void bindStructureActions(IntConsumer select) {
        configureButton(this.previousStructure, () -> select.accept(-1));
        configureButton(this.nextStructure, () -> select.accept(1));
    }

    /**
     * Replaces the current structure name shown by the authored navigation rail.
     */
    public void setStructureTitle(Component title) {
        this.structureTitle.setText(title);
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
        var scroller = this.layerScroller;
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
        if (index == 0) this.preview.showAllLayers();
        else this.preview.showLayer(index - 1);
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

    /** Updates the structure-navigation tooltips. */
    public void setStructureTooltips(Component previousStructure,
                                     Component nextStructure) {
        setTooltip(this.previousStructure, previousStructure);
        setTooltip(this.nextStructure, nextStructure);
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
     * One stable adjustment entry whose operations own their host-specific selection updates.
     */
    public record Adjustment(String stableKey,
                             Supplier<Component> label,
                             Supplier<Component> value,
                             Runnable previous,
                             Runnable next,
                             BooleanSupplier adjustable) {}
}
