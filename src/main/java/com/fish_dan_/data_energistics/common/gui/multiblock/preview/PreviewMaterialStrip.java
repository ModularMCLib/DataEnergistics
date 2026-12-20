package com.fish_dan_.data_energistics.common.gui.multiblock.preview;

import com.fish_dan_.data_energistics.common.multiblock.preview.material.PreviewMaterial;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.List;

/** Reusable hosted diagnostic strip with stable material-entry identities. */
public final class PreviewMaterialStrip extends ScrollerView {

    private static final String AMOUNT_KEY = "screen.data_energistics.multiblock_preview.material.amount";
    private static final int SLOT_SIZE = 18;
    private static final int ENTRY_GAP = 3;

    private final ObjectList<MaterialCell> cells = new ObjectArrayList<>();

    public PreviewMaterialStrip(String idPrefix) {
        if (idPrefix.isBlank()) {
            throw new IllegalArgumentException("Preview material strip id prefix cannot be blank");
        }
        setId(idPrefix + StructurePreviewPanel.MATERIALS_SUFFIX);
        style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
        scrollerStyle(style -> style
                .mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.AUTO)
                .verticalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0));
        viewPort(viewPort -> viewPort
                .layout(layout -> layout.paddingAll(0))
                .style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        viewContainer(viewContainer -> viewContainer.layout(layout -> layout
                .flexDirection(FlexDirection.ROW)
                .height(SLOT_SIZE)));
    }

    /** Updates hosted diagnostics while retaining every existing entry instance. */
    public void setMaterials(List<PreviewMaterial> materials) {
        while (cells.size() < materials.size()) {
            var cell = new MaterialCell();
            cells.add(cell);
            addScrollViewChild(cell);
        }
        for (int index = 0; index < cells.size(); index++) {
            if (index < materials.size()) cells.get(index).showMaterial(materials.get(index));
            else cells.get(index).clearMaterial();
        }
    }

    private static final class MaterialCell extends UIElement {

        private final ItemSlot slot = new ItemSlot();
        private final Label amount = new Label();

        private MaterialCell() {
            layout(layout -> layout.height(SLOT_SIZE));
            slot.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                    .left(0).top(0).width(SLOT_SIZE).height(SLOT_SIZE));
            amount.layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                    .left(SLOT_SIZE + 1).top(0).height(SLOT_SIZE));
            amount.setOverflowVisible(false);
            amount.textStyle(style -> style.adaptiveWidth(false).adaptiveHeight(false).fontSize(7.5f)
                    .textAlignHorizontal(Horizontal.LEFT).textAlignVertical(Vertical.CENTER).textShadow(false));
            addChildren(slot, amount);
        }

        private void showMaterial(PreviewMaterial material) {
            int labelWidth = Math.max(18, Long.toString(material.amount()).length() * 5 + 6);
            setDisplay(true);
            layout(layout -> layout.width(SLOT_SIZE + labelWidth + ENTRY_GAP));
            amount.layout(layout -> layout.width(labelWidth));
            slot.setItem(material.displayStack(1));
            amount.setText(Component.translatable(AMOUNT_KEY, material.amount()));
        }

        private void clearMaterial() {
            slot.setItem(ItemStack.EMPTY);
            amount.setText(Component.empty());
            setDisplay(false);
        }
    }
}
