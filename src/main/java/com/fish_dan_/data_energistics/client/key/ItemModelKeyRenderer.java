package com.fish_dan_.data_energistics.client.key;

import appeng.api.client.AEKeyRenderHandler;
import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import com.mojang.blaze3d.vertex.PoseStack;

/** Uses an ordinary item model to represent a resource with its own ME identity. */
public record ItemModelKeyRenderer<T extends AEKey>(AEItemKey icon) implements AEKeyRenderHandler<T> {

    @Override
    public void drawInGui(Minecraft minecraft, GuiGraphics graphics, int x, int y, T key) {
        AEKeyRendering.drawInGui(minecraft, graphics, x, y, this.icon);
    }

    @Override
    public void drawOnBlockFace(PoseStack pose, MultiBufferSource buffers, T key, float scale, int light, Level level) {
        AEKeyRendering.drawOnBlockFace(pose, buffers, this.icon, scale, light, level);
    }

    @Override
    public Component getDisplayName(T key) {
        return key.getDisplayName();
    }
}
