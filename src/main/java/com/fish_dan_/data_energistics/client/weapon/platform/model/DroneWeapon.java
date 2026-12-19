package com.fish_dan_.data_energistics.client.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Getter;
import org.joml.Quaternionf;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/** Interchangeable belly modules, each with its own OBJ parts and texture atlas. */
@NullMarked
@Getter
public enum DroneWeapon {

    NORMAL("item/weapon_platform/drones/weapons/normal/", false),
    SNIPER("item/weapon_platform/drones/weapons/sniper/", true),
    PLASMA("item/weapon_platform/drones/weapons/plasma/", true),
    GRENADE("item/weapon_platform/drones/weapons/grenade/", true),
    MEDICAL("item/weapon_platform/drones/weapons/medical/", true);

    private static final DronePivot GIMBAL = new DronePivot(0, 6.35f, -4.55f);
    private final ModelResourceLocation mount;
    private final ModelResourceLocation barrel;
    private final boolean articulated;

    DroneWeapon(String path, boolean articulated) {
        ResourceLocation root = Data_Energistics.id(path);
        mount = ModelResourceLocation.standalone(root.withSuffix("mount"));
        barrel = ModelResourceLocation.standalone(root.withSuffix("barrel"));
        this.articulated = articulated;
    }

    public void pose(PoseStack poses, DronePose pose, Consumer<ModelResourceLocation> part) {
        part.accept(mount);
        poses.pushPose();
        if (articulated) {
            // Cancel the hull rotation at the joint before applying the independent barrel bearing.
            GIMBAL.rotate(poses, new Quaternionf()
                    .rotationZ(-pose.flight().bodyRoll() * Mth.DEG_TO_RAD)
                    .rotateX(-pose.flight().bodyPitch() * Mth.DEG_TO_RAD)
                    .rotateY(pose.weapon().yaw() * Mth.DEG_TO_RAD)
                    .rotateX(pose.weapon().pitch() * Mth.DEG_TO_RAD));
        }
        part.accept(barrel);
        poses.popPose();
    }
}
