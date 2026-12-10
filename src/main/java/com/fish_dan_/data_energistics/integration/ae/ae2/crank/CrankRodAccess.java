package com.fish_dan_.data_energistics.integration.ae.ae2.crank;

import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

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

    /** Returns the native AE2 handle angle in radians, including a partial client frame. */
    float nativeAngle(float frame);

    /** Returns the retained doll turn progress, interpolated on the client. */
    float workAngle(float frame);

    /** A worker or a worker's saved reservation currently owns a position on the crank. */
    boolean occupiedByDolls();

    /** On the server thread, reserves a free station if this doll can reach it and the crank can work. */
    boolean tryAssignWorker(DollEntity doll);
}
