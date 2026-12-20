package com.fish_dan_.data_energistics.common.gui.trinity.pattern.physical;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.api.gui.DEUiResources.Template;
import com.fish_dan_.data_energistics.common.blockentity.trinity.TrinityPatternCoreBlockEntity;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;

import net.minecraft.world.entity.player.Player;

/** Builds the native LDLib2 NBT surface for one physical Trinity pattern core. */
public final class TrinityPatternCoreUi {

    private TrinityPatternCoreUi() {}

    /**
     * Creates a native LDLib2 container UI backed directly by the physical core and player inventories.
     *
     * @param core   pattern core whose real tier capacity supplies the grid rows
     * @param player player opening the block UI
     * @return a new native LDLib2 UI for the block menu holder
     */
    public static ModularUI create(TrinityPatternCoreBlockEntity core, Player player) {
        try {
            UI ui = Template.PATTERN_CORE.get().createUI();
            UIElement root = ui.rootElement;
            DEUiResources.require(root, "pattern_core_slots", InventorySlots.class);
            UIElement content = DEUiResources.require(root, "pattern_core_content", UIElement.class);
            var scrollbar = DEUiResources.require(content, "pattern_core_scroll", Scroller.Vertical.class);
            int scrollbarIndex = content.getChildren().indexOf(scrollbar);
            if (scrollbarIndex < 0) {
                throw new IllegalStateException("Physical pattern core authored scrollbar is detached from its content");
            }
            content.addChildAt(TrinityPatternCoreNativeGrid.create(core, scrollbar), scrollbarIndex);
            DEUiResources.require(root, "pattern_core_close", Button.class).setOnServerClick(event -> player.closeContainer());
            return ModularUI.of(ui, player);
        } catch (RuntimeException | Error failure) {
            Data_Energistics.LOGGER.error("Failed to create the native Trinity Pattern Core LDLib2 UI", failure);
            throw failure;
        }
    }
}
