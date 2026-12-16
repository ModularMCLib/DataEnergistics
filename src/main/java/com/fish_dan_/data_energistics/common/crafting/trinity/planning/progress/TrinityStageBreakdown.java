package com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress;

/** Request-local substage totals. Nested measurements overlap their parent. Disabled calls never read the clock. */
public final class TrinityStageBreakdown {

    private static final TrinitySubstage[] STAGES = TrinitySubstage.values();
    public static final TrinityStageBreakdown DISABLED = new TrinityStageBreakdown(false);
    private final boolean enabled;
    private final long[] nanos;

    public TrinityStageBreakdown(boolean enabled) {
        this.enabled = enabled;
        this.nanos = enabled ? new long[STAGES.length] : new long[0];
    }

    public long start() {
        return enabled ? System.nanoTime() : 0L;
    }

    public void record(TrinitySubstage stage, long started) {
        if (enabled) nanos[stage.ordinal()] += System.nanoTime() - started;
    }

    public String micros() {
        var result = new StringBuilder();
        for (int i = 0; i < nanos.length; i++) {
            if (nanos[i] > 0) result.append(' ').append(STAGES[i].label).append('=').append(nanos[i] / 1000);
        }
        return result.toString();
    }
}
