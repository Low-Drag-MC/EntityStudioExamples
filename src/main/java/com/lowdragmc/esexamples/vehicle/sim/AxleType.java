package com.lowdragmc.esexamples.vehicle.sim;

/**
 * Which axle a wheel sits on: decides which wheels the differential drives and which two wheels share an anti-roll bar.
 *
 * @implNote Unreal {@code EAxleType} (ChaosVehicleWheel.h), same order.
 */
public enum AxleType {
    UNDEFINED,
    FRONT,
    REAR
}
