package com.fish_dan_.data_energistics.client.widget;

import com.fish_dan_.data_energistics.client.gui.DataEnergisticsIcon;
import com.fish_dan_.data_energistics.client.screen.patternencoding.PatternInfoMenu;

import appeng.client.gui.widgets.ITooltip;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.List;

public class PatternRecipeTypeToggleButton extends Button implements ITooltip {

    private final StateChangeHandler onChange;
    private boolean enabledState = true;
    private Component detailLine = Component.empty();

    public PatternRecipeTypeToggleButton(StateChangeHandler onChange) {
        super(0, 0, 8, 8, Component.empty(), btn -> {}, DEFAULT_NARRATION);
        this.onChange = onChange;
    }

    public void setState(boolean enabled) {
        this.enabledState = enabled;
    }

    public void setDetailLine(Component detailLine) {
        this.detailLine = detailLine;
    }

    @Override
    public void onPress() {
        this.enabledState = !this.enabledState;
        this.onChange.accept(this.enabledState);
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (!this.visible) {
            return;
        }

        DataEnergisticsIcon.getBlitter(this.enabledState ? "S_PATTERN_ENCODING_ENABLED" : "S_PATTERN_ENCODING_DISABLED")
                .dest(getX(), getY())
                .blit(guiGraphics);
    }

    @Override
    public List<Component> getTooltipMessage() {
        var state = Component.translatable(this.enabledState ? "button.data_energistics.pattern_encoding_recipe_type_toggle.enabled" : "button.data_energistics.pattern_encoding_recipe_type_toggle.disabled");
        if (!PatternInfoMenu.hasEntries()) return ObjectList.of(state, this.detailLine);
        return ObjectList.of(Component.translatable("gui.data_energistics.player_terminal.transfer_info"), state, this.detailLine,
                Component.translatable("gui.data_energistics.player_terminal.transfer_info.menu_hint"));
    }

    @Override
    public Rect2i getTooltipArea() {
        return new Rect2i(getX(), getY(), width, height);
    }

    @Override
    public boolean isTooltipAreaVisible() {
        return this.visible;
    }

    /**
     * Receives primitive toggle state without allocating a boxed {@link Boolean}.
     */
    @FunctionalInterface
    public interface StateChangeHandler {

        /**
         * Applies the newly selected state.
         */
        void accept(boolean enabled);
    }
}
