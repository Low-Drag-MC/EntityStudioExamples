package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The inputs one physics step reads: the driver's keys after smoothing and response curves.
 *
 * <p>{@link #gearUp} and {@link #gearDown} shift once per step that sees them true. When one input update feeds several
 * steps, pass them to the first step only, or a single key press shifts several gears.
 *
 * @implNote Unreal {@code FControlInputs}, filled in {@code UChaosVehicleMovementComponent::Update}
 *     (ChaosVehicleMovementComponent.cpp:1877-1903). Unreal also sends the transmission type each frame; here the
 *     step reads it from {@link VehicleTransmissionSettings#automaticGears}.
 */
public final class ControlInputs {

    public double throttle;
    public double brake;
    public double steering;
    public double handbrake;
    public double pitch;
    public double roll;
    public double yaw;
    public boolean gearUp;
    public boolean gearDown;
    public boolean parking;

    public void clear() {
        throttle = 0;
        brake = 0;
        steering = 0;
        handbrake = 0;
        pitch = 0;
        roll = 0;
        yaw = 0;
        gearUp = false;
        gearDown = false;
        parking = false;
    }

    public void copyFrom(ControlInputs o) {
        throttle = o.throttle;
        brake = o.brake;
        steering = o.steering;
        handbrake = o.handbrake;
        pitch = o.pitch;
        roll = o.roll;
        yaw = o.yaw;
        gearUp = o.gearUp;
        gearDown = o.gearDown;
        parking = o.parking;
    }
}
