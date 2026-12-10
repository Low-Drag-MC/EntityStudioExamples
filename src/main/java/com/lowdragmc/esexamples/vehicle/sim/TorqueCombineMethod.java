package com.lowdragmc.esexamples.vehicle.sim;

/**
 * How a wheel's external drive and brake torques (set by gameplay, see {@link WheelState#externalDriveTorque}) mix with
 * the ones the engine and brakes produce.
 *
 * @implNote Unreal {@code ETorqueCombineMethod}; applied in {@code FSimpleWheelSim::Simulate} (WheelSystem.cpp:62-75).
 */
public enum TorqueCombineMethod {
    /** External torques are ignored. */
    NONE,
    /** External torques replace the engine and brake torques every step until changed. */
    OVERRIDE,
    /** External torques are added for one step, then cleared. */
    ADDITIVE
}
