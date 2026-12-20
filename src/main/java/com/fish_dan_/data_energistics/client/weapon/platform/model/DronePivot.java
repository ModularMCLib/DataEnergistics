package com.fish_dan_.data_energistics.client.weapon.platform.model;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;
import org.jspecify.annotations.NullMarked;

/** Blockbench model units, with the OBJ export's half-block X/Z offset applied at the joint. */
@NullMarked
public record DronePivot(float x, float y, float z) {

    public void rotate(PoseStack poses, Quaternionf rotation) {
        poses.rotateAround(rotation, x / 16 + .5f, y / 16, z / 16 + .5f);
    }

    public DronePivot mirrored() {
        return new DronePivot(-x, y, z);
    }
}
