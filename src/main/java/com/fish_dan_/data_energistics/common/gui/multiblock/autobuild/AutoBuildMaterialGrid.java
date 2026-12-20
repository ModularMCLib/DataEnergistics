package com.fish_dan_.data_energistics.common.gui.multiblock.autobuild;

import com.fish_dan_.data_energistics.common.multiblock.preview.material.PreviewMaterial;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.integration.xei.IngredientIO;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AmountFormat;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;

import java.util.List;

/**
 * Renders the fixed three-column automatic-build material viewport through its editor-authored scrollbar.
 */
final class AutoBuildMaterialGrid extends UIElement {

    private static final int COLUMN_COUNT = 3;
    private static final int VISIBLE_ROW_COUNT = 6;
    private static final int CELL_SIZE = 18;
    private static final int VISIBLE_ENTRY_COUNT = COLUMN_COUNT * VISIBLE_ROW_COUNT;

    private final MaterialCell[] cells = new MaterialCell[VISIBLE_ENTRY_COUNT];
    private final Scroller.Vertical scrollbar;
    private ObjectList<PreviewMaterial> materials = ObjectLists.emptyList();
    private int firstVisibleRow;
    private boolean overflowing;

    AutoBuildMaterialGrid(IngredientIO recipeRole, Scroller.Vertical scrollbar) {
        if (recipeRole != IngredientIO.NONE && recipeRole != IngredientIO.INPUT) {
            throw new IllegalArgumentException("Automatic-build material grid only supports NONE and INPUT roles");
        }
        this.scrollbar = scrollbar;
        setId("build_material_grid");
        addClass("trinity-build-grid");
        for (int index = 0; index < cells.length; index++) {
            cells[index] = new MaterialCell(index, recipeRole);
            addChild(cells[index]);
        }
        addEventListener(UIEvents.MOUSE_WHEEL, this::onMouseWheel);
        scrollbar.setRange(0.0F, 1.0F);
        scrollbar.setOnValueChanged(ignored -> refreshFromScrollbar());
        updateScrollbar();
    }

    /**
     * Replaces the projected material snapshot while retaining the fixed editor-sized entry tree.
     */
    void setMaterials(List<PreviewMaterial> materials) {
        this.materials = ObjectLists.unmodifiable(new ObjectArrayList<>(materials));
        this.firstVisibleRow = Math.min(this.firstVisibleRow, maxFirstVisibleRow());
        updateScrollbar();
        refreshEntries();
    }

    private void onMouseWheel(UIEvent event) {
        if (!this.overflowing || event.deltaY == 0.0F) {
            return;
        }
        this.scrollbar.scrollByWheel(event.deltaY);
        event.stopPropagation();
    }

    private void refreshFromScrollbar() {
        int maximum = maxFirstVisibleRow();
        this.firstVisibleRow = maximum == 0 ? 0 : Math.round(this.scrollbar.getNormalizedValue() * maximum);
        refreshEntries();
    }

    private void updateScrollbar() {
        int maximum = maxFirstVisibleRow();
        this.overflowing = maximum > 0;
        this.firstVisibleRow = Math.min(this.firstVisibleRow, maximum);
        float normalized = maximum == 0 ? 0.0F : (float) this.firstVisibleRow / maximum;
        float scrollDelta = maximum == 0 ? 1.0F : 1.0F / maximum;
        this.scrollbar.scrollerStyle(style -> style.scrollDelta(scrollDelta));
        this.scrollbar.setNormalizedValue(normalized, false);
        this.scrollbar.selfAndAllChildren()
                .forEach(element -> element.setAllowHitTest(this.overflowing));
    }

    private int maxFirstVisibleRow() {
        return Math.max(0, Math.ceilDiv(this.materials.size(), COLUMN_COUNT) - VISIBLE_ROW_COUNT);
    }

    private void refreshEntries() {
        int first = this.firstVisibleRow * COLUMN_COUNT;
        for (int index = 0; index < this.cells.length; index++) {
            int material = first + index;
            if (material < this.materials.size()) this.cells[index].showMaterial(this.materials.get(material));
            else this.cells[index].clearMaterial();
        }
    }

    private static final class MaterialCell extends UIElement {

        private final ItemSlot item = new MaterialItemSlot();
        private final FluidSlot fluid = new FluidSlot();
        private final Label amount = new Label();
        private final boolean recipeInput;

        private MaterialCell(int index, IngredientIO role) {
            recipeInput = role == IngredientIO.INPUT;
            addClass("trinity-build-cell");
            layout(layout -> layout.left(index % COLUMN_COUNT * CELL_SIZE).top(index / COLUMN_COUNT * CELL_SIZE));
            item.addClass("trinity-build-item");
            fluid.addClass("trinity-build-fluid");
            fluid.amountLabel.setVisible(false);
            if (recipeInput) {
                item.xeiRecipeSlot(role, 1.0f);
                fluid.xeiRecipeSlot(role, 1.0f);
            }
            amount.addClass("trinity-auto-build-material-amount");
            amount.setAllowHitTest(false);
            addChildren(item, fluid, amount);
            clearMaterial();
        }

        private void showMaterial(PreviewMaterial material) {
            setVisible(true);
            int count = recipeInput ? xeiAmount(material) : 1;
            boolean isFluid = material.key() instanceof AEFluidKey;
            item.setVisible(!isFluid);
            fluid.setVisible(isFluid);
            item.setItem(isFluid ? ItemStack.EMPTY : material.displayStack(count));
            fluid.setFluid(material.key() instanceof AEFluidKey key ? key.toStack(Math.toIntExact(material.amount())) : FluidStack.EMPTY);
            amount.setText(Component.literal(isFluid ? material.key().formatAmount(material.amount(), AmountFormat.SLOT) :
                    FormattingUtils.format(material.amount())));
        }

        private void clearMaterial() {
            item.setItem(ItemStack.EMPTY);
            fluid.setFluid(FluidStack.EMPTY);
            amount.setText(Component.empty());
            setVisible(false);
        }
    }

    private static int xeiAmount(PreviewMaterial material) {
        if (material.amount() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "XEI material amount exceeds the supported int range: " + material.amount());
        }
        return (int) material.amount();
    }

    /** Keeps the recipe count intact while the authored amount label owns visible quantity rendering. */
    private static final class MaterialItemSlot extends ItemSlot {

        @Override
        protected void drawItemStack(GUIContext guiContext, ItemStack itemStack) {
            super.drawItemStack(guiContext, itemStack.getCount() == 1 ? itemStack : itemStack.copyWithCount(1));
        }
    }
}
