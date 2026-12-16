package com.fish_dan_.data_energistics.common.part.timeemitter.expression;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record TimeExpression(boolean rawTicks, int start, int end, boolean point) {

    public static final TimeExpression ALWAYS = new TimeExpression(true, 0, 24000, false);

    public static int clockMinute(long dayTime) {
        return (Math.floorMod(dayTime, 24000) + 6000) % 24000 * 60 / 1000;
    }

    public boolean matches(int value) {
        return start <= end ? value >= start && value < end : value >= start || value < end;
    }

    // Clock expressions use seconds since midnight. Round up to the first matching game tick.
    public int gameBoundary(int value) {
        return rawTicks ? value : ((value * 5 + 17) / 18 + 18000) % 24000;
    }
}
