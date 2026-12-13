package com.fish_dan_.data_energistics.common.part.timeemitter.scheduling;

import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterSettings;
import com.fish_dan_.data_energistics.common.part.timeemitter.expression.TimeExpression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.time.Instant;
import java.time.ZoneId;

@NullMarked
public final class TimeEmitterSchedule {

    // Grid callbacks run on the server thread. Share one zone lookup per wall-clock second.
    private static long cachedSecond = Long.MIN_VALUE;
    private static long localSecond;

    private final TimeEmitterMode mode;
    private final TimeEmitterSettings settings;
    private long lastPoint = Long.MIN_VALUE;
    private int next;
    private int remaining;
    private boolean inside;

    public TimeEmitterSchedule(TimeEmitterMode mode, TimeEmitterSettings settings) {
        // An unrestricted tick timer waits one period. A window starts on its opening edge.
        this.mode = settings.clock(mode);
        this.settings = settings;
        next = this.mode == TimeEmitterMode.TICKS ? settings.period() : 0;
    }

    public int remaining() {
        return remaining;
    }

    public int next() {
        return next;
    }

    public void pause(long elapsed) {
        if (mode == TimeEmitterMode.TICKS) {
            cycle(elapsed);
        } else {
            next = 0;
            inside = false;
        }
        remaining = 0;
    }

    /** Returns the number of ticks before a possible edge, or one for wall-clock checks. */
    public int advance(long elapsed, long dayTime) {
        if (remaining > 0) remaining = elapsed >= remaining ? 0 : remaining - (int) elapsed;
        int delay = Integer.MAX_VALUE;
        if (mode == TimeEmitterMode.TICKS) {
            cycle(elapsed);
        } else {
            var expression = settings.condition();
            int value;
            long day;
            if (mode == TimeEmitterMode.GAME) {
                int tick = Math.floorMod(dayTime, 24000);
                value = expression.rawTicks() ? tick : TimeExpression.clockMinute(dayTime) * 60;
                int cycleTicks = settings.twice() ? 12000 : 24000;
                day = Math.floorDiv(dayTime, cycleTicks);
                if (settings.twice()) value %= 43200;
                delay = Math.min(distance(tick, expression.gameBoundary(expression.start()), cycleTicks),
                        distance(tick, expression.gameBoundary(expression.end()), cycleTicks));
            } else {
                long second = Math.floorDiv(System.currentTimeMillis(), 1000);
                if (second != cachedSecond) {
                    localSecond = second + ZoneId.systemDefault().getRules()
                            .getOffset(Instant.ofEpochSecond(second)).getTotalSeconds();
                    cachedSecond = second;
                }
                int cycleSeconds = settings.twice() ? 43200 : 86400;
                value = Math.floorMod(localSecond, cycleSeconds);
                day = Math.floorDiv(localSecond, cycleSeconds);
                // A wall-clock second can pass in a single server tick.
                delay = 1;
            }
            boolean matches = expression.matches(value);
            if (expression.point()) {
                if (matches && day > lastPoint) {
                    lastPoint = day;
                    remaining = settings.width();
                }
            } else {
                if (!matches) next = 0;
                else cycle(inside ? elapsed : 0);
                inside = matches;
            }
        }
        if (remaining > 0) delay = Math.min(delay, remaining);
        if (next > 0) delay = Math.min(delay, next);
        return delay;
    }

    private static int distance(int tick, int boundary, int cycleTicks) {
        return Math.floorMod(boundary - tick - 1, cycleTicks) + 1;
    }

    private void cycle(long elapsed) {
        if (elapsed < next) {
            next -= (int) elapsed;
            return;
        }
        // Keep phase when AE2 batches calls, without replaying expired pulses.
        int phase = (int) ((elapsed - next) % settings.period());
        next = settings.period() - phase;
        remaining = phase < settings.width() ? settings.width() - phase : 0;
    }

    public record Progress(long lastPoint, int next, int remaining, boolean inside) {

        public static final Codec<Progress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("lastPoint").forGetter(Progress::lastPoint),
                Codec.INT.fieldOf("next").forGetter(Progress::next),
                Codec.INT.fieldOf("remaining").forGetter(Progress::remaining),
                Codec.BOOL.fieldOf("inside").forGetter(Progress::inside)).apply(instance, Progress::new));
    }

    public Progress save(long elapsed) {
        // Saving between batched calls must not advance the live schedule.
        int passed = (int) Math.min(elapsed, Integer.MAX_VALUE);
        return new Progress(lastPoint, next == 0 ? 0 : Math.max(1, next - passed),
                Math.max(0, remaining - passed), inside);
    }

    public void restore(Progress progress) {
        lastPoint = progress.lastPoint;
        next = progress.next;
        remaining = progress.remaining;
        inside = progress.inside;
        if (next < 0 || next > settings.period() ||
                remaining < 0 || remaining > settings.width() ||
                (next > 0) != (mode == TimeEmitterMode.TICKS || inside) ||
                inside && (mode == TimeEmitterMode.TICKS || settings.condition().point())) {
            throw new IllegalArgumentException("Invalid time emitter progress");
        }
    }
}
