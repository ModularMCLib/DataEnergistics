package com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress;

/** Internal timing axes. Labels preserve the existing machine-readable log columns. */
public enum TrinitySubstage {

    EXTENSION("extension"),
    STOCK_ROUTE("stockRoute"),
    REACH_CHECK("reachCheck"),
    ROUTES("routes"),
    DEMAND("demand"),
    SCHEDULE("schedule"),
    AVAILABILITY("availability"),
    SEARCH("search"),
    CYCLE_PREPARE("cyclePrepare"),
    CYCLES("cycles"),
    DETERMINISTIC("deterministic"),
    JOINT("joint"),
    JOINT_SETUP("jointSetup"),
    JOINT_ROOT("jointRoot"),
    JOINT_EVALUATE("jointEvaluate"),
    STAGE_BUILD("stageBuild"),
    DEPENDENCIES("dependencies"),
    DEP_INDEX("depIndex"),
    DEP_ALLOCATE("depAllocate"),
    DEP_BIND("depBind"),
    STORED("stored"),
    CRAFTED("crafted"),
    SORTING("sorting"),
    NATIVE_SUMMARY("nativeSummary"),
    BLOCKS("blocks"),
    USAGE("usage"),
    INDEXES("indexes");

    public final String label;

    TrinitySubstage(String label) {
        this.label = label;
    }
}
