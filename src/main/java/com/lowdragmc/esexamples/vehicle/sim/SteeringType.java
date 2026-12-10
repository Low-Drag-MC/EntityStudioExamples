package com.lowdragmc.esexamples.vehicle.sim;

/**
 * How the steering input becomes each wheel's angle.
 *
 * @implNote Unreal {@code ESteeringType}, same order; evaluated by {@link SteeringSim}.
 */
public enum SteeringType {
    /** Every steered wheel turns by the same angle. */
    SINGLE_ANGLE,
    /** The wheel on the inside of the turn turns by a fraction of the outside wheel's angle. */
    ANGLE_RATIO,
    /** Angles from a steering-rack linkage, so the inside wheel turns more. */
    ACKERMANN
}
