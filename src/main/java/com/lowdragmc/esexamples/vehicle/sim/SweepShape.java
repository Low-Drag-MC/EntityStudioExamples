package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The shape a wheel probes the ground with.
 *
 * @implNote Unreal {@code ESweepShape} also lists Shapecast, which its wheel trace never implements (it falls through
 *     to the line trace, ChaosWheeledVehicleMovementComponent.cpp:494-499), so it is not offered.
 */
public enum SweepShape {
    /** A line down the suspension axis: cheap, sees a step only once the wheel centre is over it. */
    RAYCAST,
    /** A sphere of the wheel's radius swept down the suspension axis: rolls over edges. */
    SPHERECAST
}
