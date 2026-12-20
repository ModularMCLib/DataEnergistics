package com.fish_dan_.data_energistics.common.gui.multiblock.autobuild;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Owns the ordered adjustment-context cursor and delegates value changes to each registered entry.
 */
final class AutoBuildAdjustmentRail {

    private final Button previousContext;
    private final Button nextContext;
    private final Button previousValue;
    private final Button nextValue;
    private final Label contextValue;
    private final Label value;
    private ObjectList<AutoBuildComposition.Adjustment> adjustments = ObjectLists.emptyList();
    private int adjustmentIndex;

    AutoBuildAdjustmentRail(UIElement root) {
        this.previousContext = button(root, "build_context_previous", () -> selectRelative(-1));
        this.nextContext = button(root, "build_context_next", () -> selectRelative(1));
        this.previousValue = button(root, "build_value_previous", () -> adjustValue(false));
        this.nextValue = button(root, "build_value_next", () -> adjustValue(true));
        this.contextValue = DEUiResources.require(root, "build_context_value", Label.class);
        this.value = DEUiResources.require(root, "build_value", Label.class);
        Component context = Component.translatable("screen.data_energistics.trinity_data_core.auto_build.adjustment.context");
        DEUiResources.require(root, "build_context_title", Label.class).setText(context);
        DEUiResources.require(root, "build_value_title", Label.class)
                .setText(Component.translatable("screen.data_energistics.trinity_data_core.auto_build.adjustment.value"));
        setTooltips(this.previousContext, this.nextContext, context);
    }

    void setAdjustments(List<AutoBuildComposition.Adjustment> adjustments, @Nullable String retainedStableKey) {
        this.adjustments = ObjectLists.unmodifiable(new ObjectArrayList<>(adjustments));
        this.adjustmentIndex = indexOf(retainedStableKey);
        refresh();
    }

    @Nullable
    String activeStableKey() {
        return this.adjustments.isEmpty() ? null : this.adjustments.get(this.adjustmentIndex).stableKey();
    }

    private void selectRelative(int direction) {
        if (this.adjustments.size() < 2) {
            return;
        }
        this.adjustmentIndex = Math.floorMod(this.adjustmentIndex + direction, this.adjustments.size());
        refresh();
    }

    private void adjustValue(boolean next) {
        if (this.adjustments.isEmpty()) {
            return;
        }
        AutoBuildComposition.Adjustment active = this.adjustments.get(this.adjustmentIndex);
        if (!active.adjustable().getAsBoolean()) {
            return;
        }
        if (next) {
            active.next().run();
        } else {
            active.previous().run();
        }
    }

    private void refresh() {
        boolean multiple = this.adjustments.size() > 1;
        this.previousContext.setActive(multiple);
        this.nextContext.setActive(multiple);
        var active = this.adjustments.isEmpty() ? null : this.adjustments.get(this.adjustmentIndex);
        boolean adjustable = active != null && active.adjustable().getAsBoolean();
        this.previousValue.setActive(adjustable);
        this.nextValue.setActive(adjustable);
        Component label = active == null ? Component.empty() : active.label().get();
        this.contextValue.setText(label);
        this.value.setText(active == null ? Component.empty() : active.value().get());
        setTooltips(this.previousValue, this.nextValue, label);
    }

    private static void setTooltips(Button previous, Button next, Component label) {
        AutoBuildComposition.setTooltip(previous, Component.translatable("screen.data_energistics.multiblock_preview.previous", label));
        AutoBuildComposition.setTooltip(next, Component.translatable("screen.data_energistics.multiblock_preview.next", label));
    }

    private int indexOf(@Nullable String stableKey) {
        if (stableKey != null) {
            for (int index = 0; index < this.adjustments.size(); index++) {
                if (stableKey.equals(this.adjustments.get(index).stableKey())) {
                    return index;
                }
            }
        }
        return 0;
    }

    private static Button button(UIElement root, String id, Runnable action) {
        Button button = DEUiResources.require(root, id, Button.class);
        button.setText(Component.empty());
        button.setOnClick(event -> action.run());
        return button;
    }
}
