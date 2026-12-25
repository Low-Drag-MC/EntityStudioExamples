package com.lowdragmc.esexamples.vehicle.sim;

/**
 * What the driver is pressing right now. Read once per input update by
 * {@link VehicleSimulation#updateInputs}; axes are clamped to -1..1 there.
 *
 * @implNote Unreal's raw inputs of {@code UChaosVehicleMovementComponent} (setters ChaosVehicleMovementComponent.cpp:
 *     974-1023).
 */
public final class RawInputs {

    /** Accelerator, 0..1. */
    public double throttle;
    /** 0..1; with reverse-as-brake on it also reverses once the car has stopped. */
    public double brake;
    /** -1 left .. +1 right. */
    public double steering;
    public double pitch;
    public double roll;
    public double yaw;
    public boolean handbrake;
    /** The nitro, held. */
    public boolean nitro;
    /** Held: one gear up per physics step while true. */
    public boolean gearUp;
    /** Held: one gear down per physics step while true. */
    public boolean gearDown;
    /** Parked: full handbrake torque on every wheel. */
    public boolean parked;

    public void clear() {
        throttle = 0;
        brake = 0;
        steering = 0;
        pitch = 0;
        roll = 0;
        yaw = 0;
        handbrake = false;
        nitro = false;
        gearUp = false;
        gearDown = false;
        parked = false;
    }

    public void copyFrom(RawInputs o) {
        throttle = o.throttle;
        brake = o.brake;
        steering = o.steering;
        pitch = o.pitch;
        roll = o.roll;
        yaw = o.yaw;
        handbrake = o.handbrake;
        nitro = o.nitro;
        gearUp = o.gearUp;
        gearDown = o.gearDown;
        parked = o.parked;
    }
}
