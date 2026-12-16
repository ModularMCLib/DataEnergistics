package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollContents;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.View;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Work;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;

import net.minecraft.Util;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

public final class DollSkinModel extends UIElement {

    private static final View STANDING = new View(DollAppearance.DEFAULT, DollContents.MAX_HEALTH, true, false, Work.IDLE, 0, 0, Behavior.WANDER);
    private static final long SPIN_PERIOD_MS = 3600;

    private final DollEntity preview;
    private final UIElement card;
    private final DollAppearance appearance;
    private long hoverStart = -1;

    public DollSkinModel(DollEntity preview, UIElement card, DollAppearance appearance) {
        this.preview = preview;
        this.card = card;
        this.appearance = appearance;
        addClass("doll-card-model");
        setAllowHitTest(false);
    }

    public static DollEntity createPreview(Level level) {
        var preview = Objects.requireNonNull(DEEntities.DOLL.get().create(level));
        preview.preview(STANDING, DollAppearance.DEFAULT, new DollInventory());
        return preview;
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        float x = getPositionX();
        float y = getPositionY();
        float width = getSizeWidth();
        float height = getSizeHeight();
        if (width <= 0 || height <= 0) return;

        float yaw = 180;
        if (card.isSelfOrChildHover()) {
            long now = Util.getMillis();
            if (hoverStart < 0) hoverStart = now;
            yaw += ((now - hoverStart) % SPIN_PERIOD_MS) * (360.0F / SPIN_PERIOD_MS);
        } else {
            hoverStart = -1;
        }
        preview.applyAppearance(appearance);
        preview.yBodyRotO = preview.yBodyRot = yaw;
        preview.yHeadRotO = preview.yHeadRot = yaw;
        preview.setYRot(yaw);
        float scale = preview.getScale();
        var offset = new Vector3f(0.0F, preview.getBbHeight() / 2.0F + 0.12F * scale, 0.0F);
        var rotation = new Quaternionf().rotateZ(Mth.PI);

        context.graphics.flush();
        context.enableScissor(x, y, width, height);
        try {
            InventoryScreen.renderEntityInInventory(context.graphics, x + width / 2, y + height / 2,
                    Math.min(width, height) * 0.9F / scale, offset, rotation, new Quaternionf(), preview);
        } finally {
            context.disableScissor();
        }
    }
}
