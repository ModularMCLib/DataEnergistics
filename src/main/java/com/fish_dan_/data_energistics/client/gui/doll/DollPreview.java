package com.fish_dan_.data_energistics.client.gui.doll;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.Objects;
import java.util.function.Supplier;

public final class DollPreview extends UIElement {

    private final DollMenu menu;
    private final Supplier<DollAppearance> selection;
    private final DollEntity preview;

    public DollPreview(DollMenu menu, Supplier<DollAppearance> selection) {
        this.menu = menu;
        this.selection = selection;
        this.preview = Objects.requireNonNull(DEEntities.DOLL.get().create(menu.player().level()));
        setAllowHitTest(false);
        addEventListener(UIEvents.TICK, event -> {
            preview.tickCount++;
            preview.walkAnimation.update(menu.view().walkAnimationSpeed(), 0.4F);
        });
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        super.drawBackgroundAdditional(context);
        preview.preview(menu.view(), selection.get(), menu.dollInventory());
        int x = (int) getPositionX();
        int y = (int) getPositionY();
        context.graphics.flush();
        InventoryScreen.renderEntityInInventoryFollowsMouse(context.graphics, x, y, x + (int) getSizeWidth(),
                y + (int) getSizeHeight(), 35, 0.12F, x + getSizeWidth() / 2, y + getSizeHeight() / 2, preview);
    }
}
