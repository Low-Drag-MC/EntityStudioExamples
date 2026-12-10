package com.lowdragmc.esexamples.vehicle.sim;

/**
 * What moves an aerofoil's control surface.
 *
 * @implNote Unreal {@code EVehicleAerofoilType}, same order; mapped to inputs in
 *     {@code UChaosVehicleSimulation::ApplyInput} (ChaosVehicleMovementComponent.cpp:212-238).
 */
public enum AerofoilType {
    /** A fixed spoiler: no control surface. */
    FIXED,
    /** Moved by roll input, opposite on the two sides of the car; its centre of lift moves with the angle of attack. */
    WING,
    /** Moved by yaw input. */
    RUDDER,
    /** Moved by pitch input. */
    ELEVATOR
}
