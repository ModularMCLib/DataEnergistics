package com.fish_dan_.data_energistics.client.weapon.platform.animation;

import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;

import org.jspecify.annotations.NullMarked;

/** Local joint inputs shared by the parked item and the interpolated flight. */
@NullMarked
public record DronePose(DroneFlightPose flight, DroneWeaponPose weapon, double phase, float phaseStep) {

    public static final DronePose PARKED = new DronePose(new DroneFlightPose(0, 0, 0, 0), new DroneWeaponPose(0, 0), 0, 0);

    public static DronePose sample(FloatingGunFlight entity, float yaw, float partialTick) {
        var velocity = entity.flightVelocity(partialTick);
        var acceleration = entity.flightAcceleration(partialTick);
        var flight = DroneFlightPose.sample(velocity.x, velocity.y, velocity.z, acceleration.x, acceleration.y, acceleration.z,
                yaw, entity.flightTurnRate(partialTick));
        var aim = DroneWeaponPose.sample(yaw, entity.aimingYaw(partialTick), entity.getViewXRot(partialTick));
        double phase = (entity.tickCount + (double) partialTick) * 52.7 + entity.getId() * 39.0;
        return new DronePose(flight, aim, phase, 23);
    }

    public float rotorAngle(int index) {
        return (float) ((phase + index * phaseStep) % 360);
    }
}
