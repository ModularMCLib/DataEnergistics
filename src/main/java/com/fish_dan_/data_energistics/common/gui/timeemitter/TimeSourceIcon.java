package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;

import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import org.jspecify.annotations.NullMarked;

import static com.lowdragmc.lowdraglib2.gui.util.DrawerHelper.drawSolidRect;

/** Pixel-aligned glyphs for the LDLib2 clock selector. */
@NullMarked
enum TimeSourceIcon implements IGuiTexture {

    SUNRISE,
    CLOCK;

    @Override
    public IGuiTexture copy() {
        return this;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void draw(GuiGraphics graphics, float mouseX, float mouseY, float x, float y,
                     float width, float height, float partialTicks) {
        float cx = x + (width - 1) / 2;
        float cy = y + (height - 1) / 2;
        drawGlyph(graphics, cx + 1, cy + 1, true);
        drawGlyph(graphics, cx, cy, false);
    }

    @OnlyIn(Dist.CLIENT)
    private void drawGlyph(GuiGraphics graphics, float cx, float cy, boolean shadow) {
        if (this == SUNRISE) {
            int gold = shadow ? 0xFF413F54 : 0xFFFFCE65;
            drawSolidRect(graphics, cx, cy - 5, 1, 2, gold);
            for (int side = -1; side <= 1; side += 2) {
                drawSolidRect(graphics, cx + side * 4, cy - 3, 1, 1, gold);
                drawSolidRect(graphics, cx + side * 3, cy - 2, 1, 1, gold);
                drawSolidRect(graphics, cx + side * 5, cy + 1, 1, 1, gold);
            }
            drawSolidRect(graphics, cx - 1, cy - 1, 3, 1, shadow ? 0xFF413F54 : 0xFFFFEDAD);
            drawSolidRect(graphics, cx - 2, cy, 5, 1, gold);
            drawSolidRect(graphics, cx - 3, cy + 1, 7, 1, gold);
            drawSolidRect(graphics, cx - 6, cy + 3, 13, 1, shadow ? 0xFF413F54 : 0xFFE5EBFF);
            drawSolidRect(graphics, cx - 3, cy + 5, 7, 1, shadow ? 0xFF413F54 : 0xFFABBADA);
        } else {
            int rim = shadow ? 0xFF413F54 : 0xFFE5EBFF;
            drawSolidRect(graphics, cx - 3, cy - 5, 7, 1, rim);
            drawSolidRect(graphics, cx - 3, cy + 5, 7, 1, rim);
            for (int side = -1; side <= 1; side += 2) {
                drawSolidRect(graphics, cx + side * 5, cy - 3, 1, 7, rim);
                drawSolidRect(graphics, cx + side * 4, cy - 4, 1, 1, rim);
                drawSolidRect(graphics, cx + side * 4, cy + 4, 1, 1, rim);
            }
            int hand = shadow ? 0xFF413F54 : 0xFF88E4FF;
            drawSolidRect(graphics, cx, cy - 3, 1, 4, hand);
            drawSolidRect(graphics, cx + 1, cy, 3, 1, hand);
        }
    }
}
