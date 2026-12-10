package com.lowdragmc.esexamples.vehicle.sim;

/**
 * Which wheels the engine drives.
 *
 * @implNote Unreal {@code EVehicleDifferential}, same order; resolved by {@link Differential}.
 */
public enum DifferentialType {
    /** Each wheel's own "driven by the engine" switch decides, torque split evenly. */
    UNDEFINED,
    ALL_WHEEL_DRIVE,
    FRONT_WHEEL_DRIVE,
    REAR_WHEEL_DRIVE
}
