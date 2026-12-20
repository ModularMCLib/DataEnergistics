package com.fish_dan_.data_energistics.common.gui.trinity.pattern.physical;

import com.fish_dan_.data_energistics.common.blockentity.trinity.TrinityPatternCoreBlockEntity;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityPatternCatalogView;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import appeng.api.inventories.InternalInventory;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/**
 * Native LDLib2 pattern grid for one physical core.
 *
 * <p>
 * Every tier keeps its real 72, 144, or 576-slot inventory. Each capacity is an exact number of nine-slot rows, and
 * the clipped content scrolls one whole row at a time.
 * </p>
 */
final class TrinityPatternCoreNativeGrid extends UIElement {

    private static final int COLUMN_COUNT = TrinityPatternCatalogView.COLUMN_COUNT;
    private static final int VISIBLE_ROW_COUNT = TrinityPatternCatalogView.ROW_COUNT;
    private static final int SLOT_SIZE = 18;
    private final UIElement rowContent = new UIElement();
    private final Scroller.Vertical scrollbar;
    private final int totalRows;
    private final int maximumFirstRow;

    private TrinityPatternCoreNativeGrid(TrinityPatternCoreBlockEntity core, Scroller.Vertical scrollbar) {
        this.scrollbar = scrollbar;
        int capacity = core.patternCapacity();
        this.totalRows = rowsForCapacity(capacity);
        this.maximumFirstRow = Math.max(0, this.totalRows - VISIBLE_ROW_COUNT);
        setId(TrinityPatternCoreNbtLayout.CONTENT_ID + "_grid");
        addClass("trinity-pattern-grid");
        this.rowContent.addClass("trinity-pattern-rows");
        this.rowContent.layout(layout -> layout.height(this.totalRows * SLOT_SIZE));
        addChild(this.rowContent);

        InternalInventory patterns = core.patternInventory();
        Container inventory = patterns.toContainer();
        for (int row = 0; row < this.totalRows; row++) {
            addRowBackground(row);
        }
        for (int index = 0; index < capacity; index++) {
            addPatternSlot(inventory, index);
        }

        configureScrollbar();
        addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (event.deltaY != 0 && this.maximumFirstRow > 0) {
                this.scrollbar.scrollByWheel(event.deltaY);
                event.stopPropagation();
            }
        });
    }

    static TrinityPatternCoreNativeGrid create(TrinityPatternCoreBlockEntity core, Scroller.Vertical scrollbar) {
        return new TrinityPatternCoreNativeGrid(core, scrollbar);
    }

    private void addRowBackground(int row) {
        UIElement background = new UIElement();
        background.setAllowHitTest(false);
        background.addClass("trinity-pattern-row");
        background.layout(layout -> layout.top(row * SLOT_SIZE));
        this.rowContent.addChild(background);
    }

    private void addPatternSlot(Container inventory, int index) {
        int column = index % COLUMN_COUNT;
        int row = index / COLUMN_COUNT;
        ItemSlot slot = new ItemSlot(new Slot(inventory, index, 0, 0));
        slot.setId(TrinityPatternCoreNbtLayout.CONTENT_ID + "_slot_" + index);
        slot.addClass("trinity-pattern-slot");
        slot.layout(layout -> layout.left(column * SLOT_SIZE).top(row * SLOT_SIZE));
        this.rowContent.addChild(slot);
    }

    private void configureScrollbar() {
        boolean scrollable = this.maximumFirstRow > 0;
        this.scrollbar.setRange(0.0F, 1.0F);
        this.scrollbar.setScrollBarSize(100.0F * Math.min(1.0F, (float) VISIBLE_ROW_COUNT / this.totalRows));
        this.scrollbar.scrollerStyle(style -> style.scrollDelta(
                scrollable ? 1.0F / this.maximumFirstRow : 1.0F));
        this.scrollbar.setActive(scrollable);
        this.scrollbar.selfAndAllChildren().forEach(element -> element.setAllowHitTest(scrollable));
        this.scrollbar.setNormalizedValue(0.0F, false);
        this.scrollbar.setOnValueChanged(this::scrollToNormalizedRow);
        scrollToNormalizedRow(0.0F);
    }

    private void scrollToNormalizedRow(float normalizedValue) {
        int firstRow = Math.round(Math.clamp(normalizedValue, 0.0F, 1.0F) * this.maximumFirstRow);
        this.rowContent.layout(layout -> layout.top(-firstRow * SLOT_SIZE));
        if (this.maximumFirstRow > 0) {
            this.scrollbar.setNormalizedValue((float) firstRow / this.maximumFirstRow, false);
        }
    }

    private static int rowsForCapacity(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Pattern core capacity must be positive");
        }
        if (capacity % COLUMN_COUNT != 0) {
            throw new IllegalArgumentException("Pattern core capacity must contain complete nine-slot rows");
        }
        return capacity / COLUMN_COUNT;
    }
}
