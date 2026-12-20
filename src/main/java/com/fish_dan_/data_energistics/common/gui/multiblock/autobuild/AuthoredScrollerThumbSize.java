package com.fish_dan_.data_energistics.common.gui.multiblock.autobuild;

import com.lowdragmc.lowdraglib2.gui.ui.elements.Scroller;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

/** Keeps LDLib2's logical travel calculation aligned with the fixed LSS thumb length. */
final class AuthoredScrollerThumbSize {

    private static final float SIZE_EPSILON = 0.0001F;

    private AuthoredScrollerThumbSize() {}

    static void bind(Scroller scroller) {
        var track = scroller.scrollBar.getParent();
        if (track == null || track.getParent() != scroller.scrollContainer) {
            throw new IllegalStateException("Authored scroller thumb is detached from its track");
        }
        scroller.addClass("trinity-build-scroller");
        track.addEventListener(UIEvents.LAYOUT_CHANGED, ignored -> synchronize(scroller));
        scroller.scrollBar.addEventListener(UIEvents.LAYOUT_CHANGED, ignored -> synchronize(scroller));
        synchronize(scroller);
    }

    private static void synchronize(Scroller scroller) {
        var track = scroller.scrollBar.getParent();
        boolean vertical = scroller instanceof Scroller.Vertical;
        float thumbLength = vertical ? scroller.scrollBar.getSizeHeight() : scroller.scrollBar.getSizeWidth();
        float trackLength = vertical ? track.getContentHeight() : track.getContentWidth();
        if (thumbLength <= 0.0F || trackLength <= 0.0F) {
            return;
        }
        float percentage = Math.min(100.0F, thumbLength * 100.0F / trackLength);
        if (Math.abs(scroller.getScrollerStyle().scrollBarSize() - percentage) > SIZE_EPSILON) {
            scroller.setScrollBarSize(percentage);
        }
    }
}
