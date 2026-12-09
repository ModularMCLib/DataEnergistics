package com.fish_dan_.data_energistics.integration.ae.ae2.crank;

/**
 * Rod state on AE2's wooden crank block entity. Mutation belongs to the logical
 * server and is saved and sent through the block entity's update stream.
 */
public interface CrankRodAccess {

    int MAX_RODS = 4;

    int rodCount();

    /** Replaces a validated count and updates the crank's persistent and client state. */
    void setRodCount(int count);

    /** Whether AE2 is still advancing a manually started turn. */
    boolean nativeTurning();
}
