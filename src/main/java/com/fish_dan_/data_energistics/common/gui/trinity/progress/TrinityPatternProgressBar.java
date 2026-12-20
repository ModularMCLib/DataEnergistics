package com.fish_dan_.data_energistics.common.gui.trinity.progress;

import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot.Operation;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternMaintenanceSnapshot.Stage;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import org.jspecify.annotations.Nullable;

/** Clips a full-length fill so that the repeated texture stays aligned as the value changes. */
public final class TrinityPatternProgressBar extends UIElement {

    private enum Orientation {

        HORIZONTAL("trinity-progress-horizontal", 169),
        VERTICAL("trinity-progress-vertical", 148);

        final String style;
        final int length;

        Orientation(String style, int length) {
            this.style = style;
            this.length = length;
        }
    }

    private enum Appearance {

        CAPACITY("trinity-capacity"),
        MIGRATION("trinity-migration"),
        REFUND("trinity-refund"),
        COMPLETED("trinity-completed"),
        FAILED("trinity-failed");

        final String style;

        Appearance(String style) {
            this.style = style;
        }
    }

    private final Orientation orientation;
    private final UIElement reveal = new UIElement();
    private final UIElement fill = new UIElement();
    private @Nullable Appearance appearance;

    private TrinityPatternProgressBar(String id, Orientation orientation) {
        this.orientation = orientation;
        setId(id);
        addClass(orientation.style);
        setAllowHitTest(false);
        this.reveal.setId(id + "_reveal");
        this.reveal.addClass("trinity-progress-reveal");
        this.reveal.setAllowHitTest(false);
        this.fill.setId(id + "_fill");
        this.fill.addClass("trinity-progress-fill");
        this.fill.setAllowHitTest(false);
        this.reveal.addChild(this.fill);
        addChild(this.reveal);
        clearProgress();
    }

    public static TrinityPatternProgressBar horizontal(String id) {
        return new TrinityPatternProgressBar(id, Orientation.HORIZONTAL);
    }

    public static TrinityPatternProgressBar vertical(String id) {
        return new TrinityPatternProgressBar(id, Orientation.VERTICAL);
    }

    /** Updates the visible fraction and maintenance state on the UI thread. Only vertical bars show idle capacity. */
    public void setProgress(float progress, Operation operation, Stage stage) {
        Appearance next = switch (stage) {
            case COMPLETED -> Appearance.COMPLETED;
            case FAILED, CANCELLED -> Appearance.FAILED;
            default -> switch (operation) {
                case IDLE -> Appearance.CAPACITY;
                case MIGRATION -> Appearance.MIGRATION;
                case REFUND_PATTERNS -> Appearance.REFUND;
            };
        };
        if (next == Appearance.CAPACITY && this.orientation == Orientation.HORIZONTAL) {
            throw new IllegalStateException("Idle maintenance has no horizontal progress texture");
        }
        if (this.appearance != next) {
            if (this.appearance != null) this.fill.removeClass(this.appearance.style);
            this.fill.addClass(next.style);
            this.appearance = next;
        }
        updateReveal(Math.round(progress * this.orientation.length));
    }

    /** Hides the repeated fill while retaining the track background. */
    public void clearProgress() {
        updateReveal(0);
    }

    private void updateReveal(int filledPixels) {
        if (this.orientation == Orientation.HORIZONTAL) {
            this.reveal.layout(layout -> layout.width(filledPixels));
        } else {
            this.reveal.layout(layout -> layout.height(filledPixels));
        }
    }
}
