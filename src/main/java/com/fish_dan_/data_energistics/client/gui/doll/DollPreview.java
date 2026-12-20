package com.fish_dan_.data_energistics.client.gui.doll;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.batch.UIBatching;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;
import java.util.function.Supplier;

public final class DollPreview extends UIElement {

    private final DollMenu menu;
    private final Supplier<DollAppearance> selection;
    private final DollEntity preview;

    public DollPreview(DollMenu menu, Supplier<DollAppearance> selection) {
        this.menu = menu;
        this.selection = selection;
        this.preview = Objects.requireNonNull(DEEntities.DOLL.get().create(menu.getPlayer().level()));
        preview.yBodyRotO = preview.yBodyRot = 180.0F;
        preview.setYRot(180.0F);
        setAllowHitTest(false);
        addEventListener(UIEvents.TICK, event -> {
            preview.tickCount++;
            preview.walkAnimation.update(menu.getView().walkAnimationSpeed(), 0.4F);
        });
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        super.drawBackgroundAdditional(context);
        preview.preview(menu.getView(), selection.get(), menu.getDollInventory());
        int x = (int) getPositionX();
        int y = (int) getPositionY();
        int right = x + (int) getSizeWidth();
        int bottom = y + (int) getSizeHeight();
        float centerX = (x + right) / 2.0F;
        float centerY = (y + bottom) / 2.0F;
        // At the preview's scale, the standing face is above center while the seated face is near center.
        float faceY = centerY - (preview.isActive() ? 9.0F : 1.0F);
        float yaw = (float) Math.atan((centerX - context.mouseX) / 24.0F) * 30.0F;
        float pitch = (float) Math.atan((context.mouseY - faceY) / 24.0F) * 22.0F;
        preview.yHeadRotO = preview.yHeadRot = preview.yBodyRot + yaw;
        preview.xRotO = pitch;
        preview.setXRot(pitch);

        drawModel(context, preview, x, y, right - x, bottom - y, 35.0F);
    }

    /** Draws a posed doll on the render thread, keeping entity lighting and clipping local to the preview. */
    public static void drawModel(GUIContext context, DollEntity preview, float x, float y, float width, float height, float size) {
        context.graphics.flush();
        UIBatching.drawImmediately(() -> {
            float scale = preview.getScale();
            var offset = new Vector3f(0.0F, preview.getBbHeight() / 2.0F + 0.12F * scale, 0.0F);
            context.enableScissor(x, y, width, height);
            try {
                InventoryScreen.renderEntityInInventory(context.graphics, x + width / 2, y + height / 2, size / scale,
                        offset, new Quaternionf().rotateZ(Mth.PI), new Quaternionf(), preview);
            } finally {
                context.disableScissor();
            }
        });
    }
}
