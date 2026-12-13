package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.common.menu.timeemitter.TimeEmitterMenu;
import com.fish_dan_.data_energistics.common.part.timeemitter.expression.TimeExpression;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static com.fish_dan_.data_energistics.common.gui.timeemitter.TimeEmitterUi.*;

@NullMarked
final class TimeEmitterClockPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss 'UTC'xxx", Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss VV", Locale.ROOT);
    private final TimeEmitterMenu menu;
    private final Label game;
    private final Label real;
    private long syncMillis;
    private long syncNanos;
    private int elapsed;
    private long dayTime;
    private long displayedSecond = -1;
    private Component date = Component.empty();

    TimeEmitterClockPanel(UIElement root, TimeEmitterMenu menu) {
        this.menu = menu;
        game = label(root, 8, 16, 161, Component.empty());
        real = label(root, 8, 27, 161, Component.empty());
        tip(game, () -> text("day", Math.floorDiv(dayTime, 24000), Math.floorMod(dayTime, 24000)));
        tip(real, () -> date);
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
                    digits(minute / 60) + ":" + digits(minute % 60), tick));
        }
        long second = (syncMillis + (System.nanoTime() - syncNanos) / 1_000_000) / 1000;
        if (displayedSecond != second) {
            displayedSecond = second;
            var now = Instant.ofEpochSecond(second).atZone(ZoneId.of(state.zone()));
            real.setText(text("real_clock", CLOCK.format(now)));
            date = Component.literal(DATE.format(now));
        }
    }

    private static String digits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }

    int countdown() {
        return Math.max(0, menu.status().countdown() - elapsed);
    }
}
