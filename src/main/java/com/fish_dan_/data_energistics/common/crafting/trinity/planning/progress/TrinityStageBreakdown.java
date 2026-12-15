package com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;

/** Request-local substage totals. Nested measurements overlap their parent. Disabled calls never read the clock. */
public final class TrinityStageBreakdown {

    public static final TrinityStageBreakdown DISABLED = new TrinityStageBreakdown(false);
    private final boolean enabled;
    private final Object2LongLinkedOpenHashMap<String> nanos = new Object2LongLinkedOpenHashMap<>();

    public TrinityStageBreakdown(boolean enabled) {
        this.enabled = enabled;
    }

    public long start() {
        return enabled ? System.nanoTime() : 0L;
    }

    public void record(String name, long started) {
        if (enabled) nanos.addTo(name, System.nanoTime() - started);
    }

    public String micros() {
        var result = new StringBuilder();
        nanos.object2LongEntrySet().forEach(entry -> result.append(' ').append(entry.getKey()).append('=').append(entry.getLongValue() / 1000));
        return result.toString();
    }
}
