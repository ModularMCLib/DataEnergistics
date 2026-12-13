package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterSettings;
import com.fish_dan_.data_energistics.common.part.timeemitter.expression.TimeExpression;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static com.fish_dan_.data_energistics.common.gui.timeemitter.TimeEmitterUi.*;

@NullMarked
final class TimeEmitterClockPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss 'UTC'xxx", Locale.ROOT);
    private static final DateTimeFormatter HALF_CLOCK = DateTimeFormatter.ofPattern("hh:mm:ss a 'UTC'xxx", Locale.US);
    private static final DateTimeFormatter HALF_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd hh:mm:ss a VV", Locale.US);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss VV", Locale.ROOT);
    private final TimeEmitterMenu menu;
    private final Label game;
    private final Label real;
    private long syncMillis;
    private long syncNanos;
    private int elapsed;
    private long dayTime;
    private long displayedSecond = -1;
    private int clientOffset;
    private boolean twelve;
    private Component date = Component.empty();

    TimeEmitterClockPanel(UIElement root, TimeEmitterMenu menu) {
        this.menu = menu;
        game = label(root, 8, 16, 161, Component.empty());
        real = label(root, 8, 27, 161, Component.empty());
        tip(game, () -> text("day", Math.floorDiv(dayTime, 24000), Math.floorMod(dayTime, 24000)));
        tip(real, () -> date);
    }

    void setTwelve(boolean twelve) {
        this.twelve = twelve;
        displayedSecond = -1;
    }

    void tick() {
        var state = menu.status();
        if (syncMillis != state.wallMillis()) {
            syncMillis = state.wallMillis();
            syncNanos = System.nanoTime();
            elapsed = 0;
        } else {
            elapsed++;
        }
        long current = state.dayTime() + (state.daylight() ? elapsed : 0);
        if (current != dayTime || displayedSecond == -1) {
            dayTime = current;
            int minute = TimeExpression.clockMinute(dayTime);
            int tick = Math.floorMod(dayTime, 24000);
            game.setText(text("game_clock", tick < 12000 ? "☀" : "☽",
                    digits(twelve ? (minute / 60 + 11) % 12 + 1 : minute / 60) + ":" + digits(minute % 60) +
                            (twelve ? minute < 720 ? " AM" : " PM" : ""),
                    tick));
        }
        long second = (syncMillis + (System.nanoTime() - syncNanos) / 1_000_000) / 1000;
        if (displayedSecond != second) {
            displayedSecond = second;
            var instant = Instant.ofEpochSecond(second);
            var now = instant.atZone(ZoneId.systemDefault());
            clientOffset = now.getOffset().getTotalSeconds() - ZoneId.of(state.zone()).getRules().getOffset(instant).getTotalSeconds();
            real.setText(text("real_clock", (twelve ? HALF_CLOCK : CLOCK).format(now)));
            date = Component.literal((twelve ? HALF_DATE : DATE).format(now));
        }
    }

    int clientOffset() {
        return clientOffset;
    }

    // Comparisons are bounded by midnight in the input zone. Shift both edges so the
    // same daily interval is active even when it spans midnight in the other zone.
    static String shift(TimeEmitterSettings settings, TimeEmitterMode mode, int seconds) {
        if (seconds == 0 || settings.clock(mode) != TimeEmitterMode.REAL) return settings.text();
        var condition = settings.condition();
        int start = condition.start();
        int end = condition.end();
        int cycle = settings.twice() ? 43200 : 86400;
        if (start == end || end - start == cycle) return settings.text();
        if (condition.point()) return clock(start + seconds, cycle, end - start == 1);
        String prefix = mode == TimeEmitterMode.TICKS ? "real " : "";
        return prefix + clock(start + seconds, cycle, false) + "~" + clock(end + seconds, cycle, false);
    }

    private static String clock(int value, int cycle, boolean includeSeconds) {
        var time = LocalTime.ofSecondOfDay(Math.floorMod(value, cycle));
        String minute = digits(time.getHour()) + ":" + digits(time.getMinute());
        return includeSeconds || time.getSecond() != 0 ? minute + ":" + digits(time.getSecond()) : minute;
    }

    private static String digits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }

    int countdown() {
        return Math.max(0, menu.status().countdown() - elapsed);
    }
}
