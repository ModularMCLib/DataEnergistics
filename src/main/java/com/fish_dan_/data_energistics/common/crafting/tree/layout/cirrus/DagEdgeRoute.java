package com.fish_dan_.data_energistics.common.crafting.tree.layout.cirrus;

/** The exact upstream edge kinds used by the native layout/coloring algorithm. */
public final class DagEdgeRoute {

    private DagEdgeRoute() {}

    public enum EdgeKind {

        material,
        catalyst,
        machine,
        autoLine,
        loopBack,
        cycleFeed,
        cycleTransfer,
        cycleOutput;

        public boolean isCycleInternal() {
            return this == loopBack || this == cycleFeed || this == cycleTransfer || this == cycleOutput;
        }
    }
}
