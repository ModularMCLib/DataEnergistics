package com.fish_dan_.data_energistics.client.screen.doll;

import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;

import com.lowdragmc.lowdraglib2.gui.holder.IModularUIHolderMenu;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Objects;

/** Native menu shell. LDLib2 owns the mounted presentation and its input routing. */
public final class DollScreen extends AbstractContainerScreen<DollMenu> {

    public DollScreen(DollMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        ModularUI ui = Objects.requireNonNull(((IModularUIHolderMenu) (Object) menu).getModularUI());
        imageWidth = (int) ui.getWidth();
        imageHeight = (int) ui.getHeight();
        super.init();
        leftPos = Math.round(ui.getLeftPos());
        topPos = Math.round(ui.getTopPos());
        setFocused(ui.getWidget());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {}

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}
}
