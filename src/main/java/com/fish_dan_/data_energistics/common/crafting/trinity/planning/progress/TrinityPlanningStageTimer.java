package com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress;

import java.util.concurrent.TimeUnit;

/** Worker-confined timer. Repeated phase updates are forwarded without sampling the clock again. */
public final class TrinityPlanningStageTimer implements TrinityPlanningProgressReporter {

    private final TrinityStageBreakdown breakdown = new TrinityStageBreakdown(true);

    public TrinityStageBreakdown breakdown() {
        return breakdown;
    }

    private final TrinityPlanningProgressReporter delegate;
    private final long[] durations = new long[TrinityPlanningProgressPhase.values().length];
    private TrinityPlanningProgressPhase phase = TrinityPlanningProgressPhase.QUEUED;
    private long previous = System.nanoTime();

    /** Start at worker entry, after executor admission. */
    public TrinityPlanningStageTimer(TrinityPlanningProgressReporter delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(TrinityPlanningProgress progress) {
        if (progress.phase() != this.phase) {
            advance(System.nanoTime());
            this.phase = progress.phase();
        }
        this.delegate.publish(progress);
    }

    private void advance(long now) {
        this.durations[this.phase.ordinal()] += now - this.previous;
        this.previous = now;
    }

    /** Report once after completion. The interval before the first phase is worker setup. */
    public String finish(long completed) {
        advance(completed);
        var stages = new StringBuilder();
        for (var current : TrinityPlanningProgressPhase.values()) {
            long nanos = this.durations[current.ordinal()];
            if (nanos > 0) {
                stages.append(' ').append(current == TrinityPlanningProgressPhase.QUEUED ? "SETUP" : current.name())
                        .append('=').append(TimeUnit.NANOSECONDS.toMicros(nanos));
            }
        }
        return stages.append(breakdown.micros()).toString();
    }
}
