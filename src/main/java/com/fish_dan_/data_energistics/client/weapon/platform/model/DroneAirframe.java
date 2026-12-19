package com.fish_dan_.data_energistics.client.weapon.platform.model;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;

import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.joml.Quaternionf;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/** Client geometry and wing-root calibration from the two Blockbench source models. */
@NullMarked
@Getter
public enum DroneAirframe {

    WHITE("item/weapon_platform/drones/white/", "item/weapon_platform/floating_gun/drones/white",
            new WingPair(new DronePivot(-4, 8.75f, -.1f), new DronePivot(-9.5f, 8.7f, -2.1f), -12, -7, -10),
            new WingPair(new DronePivot(-2.9f, 8.75f, 3.6f), new DronePivot(-6.8f, 8.7f, 5.8f), 12, 9, 14)),
    BLACK("item/weapon_platform/drones/black/", "item/weapon_platform/floating_gun/drones/black",
            new WingPair(new DronePivot(-2.9f, 8.75f, -3.6f), new DronePivot(-6.8f, 8.7f, -5.8f), -4, -7, 12),
            new WingPair(new DronePivot(-3.35f, 8.75f, 1.8f), new DronePivot(-9.5f, 8.7f, 2.1f), 0, 5, 14));

    private final ModelResourceLocation body;
    private final Material particle;
    private final ResourceLocation texture;
    private final ObjectList<Wing> wings;

    DroneAirframe(String path, String skin, WingPair front, WingPair rear) {
        ResourceLocation root = Data_Energistics.id(path);
        body = ModelResourceLocation.standalone(root.withSuffix("body"));
        particle = new Material(InventoryMenu.BLOCK_ATLAS, Data_Energistics.id(skin));
        texture = particle.texture().withPrefix("textures/").withSuffix(".png");
        wings = ObjectList.of(front.wing(root, Station.FRONT_LEFT), front.wing(root, Station.FRONT_RIGHT),
                rear.wing(root, Station.REAR_LEFT), rear.wing(root, Station.REAR_RIGHT));
    }

    public void pose(PoseStack poses, DronePose pose, Consumer<ModelResourceLocation> part) {
        part.accept(body);
        for (int index = 0; index < wings.size(); index++) {
            Wing wing = wings.get(index);
            poses.pushPose();
            wing.tilt(poses, pose);
            part.accept(wing.model);
            float angle = pose.rotorAngle(index);
            wing.rotorPivot.rotate(poses, Axis.YP.rotationDegrees(wing.station.front == wing.station.left ? angle : -angle));
            part.accept(wing.rotor);
            poses.popPose();
        }
    }

    @RequiredArgsConstructor
    public enum Station {

        FRONT_LEFT("wing_front_left", "rotor_front_left", true, true),
        FRONT_RIGHT("wing_front_right", "rotor_front_right", true, false),
        REAR_LEFT("wing_rear_left", "rotor_rear_left", false, true),
        REAR_RIGHT("wing_rear_right", "rotor_rear_right", false, false);

        private final String wing;
        private final String rotor;
        private final boolean front;
        private final boolean left;
    }

    /** Mirror only the calibration. Each side keeps its own mesh, UVs and independent flight response. */
    private record WingPair(DronePivot hinge, DronePivot rotor, float pitch, float sweep, float roll) {

        private Wing wing(ResourceLocation root, Station station) {
            return new Wing(ModelResourceLocation.standalone(root.withSuffix(station.wing)), ModelResourceLocation.standalone(root.withSuffix(station.rotor)),
                    station.left ? hinge : hinge.mirrored(), station.left ? rotor : rotor.mirrored(),
                    pitch, station.left ? sweep : -sweep, station.left ? roll : -roll, station);
        }
    }

    public record Wing(ModelResourceLocation model, ModelResourceLocation rotor, DronePivot hinge, DronePivot rotorPivot,
                       float pitch, float sweep, float roll, Station station) {

        private void tilt(PoseStack poses, DronePose pose) {
            var motion = pose.flight();
            hinge.rotate(poses, new Quaternionf().rotationZYX(
                    (roll + motion.roll(station.front, station.left)) * Mth.DEG_TO_RAD,
                    (sweep + motion.sweep(station.front, station.left)) * Mth.DEG_TO_RAD,
                    (pitch + motion.pitch(station.front, station.left)) * Mth.DEG_TO_RAD));
        }
    }
}
