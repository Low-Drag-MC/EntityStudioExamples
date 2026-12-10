package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3dc;

/**
 * The body side of the suspension's hard stop, implemented by the caller's physics: it reports the body's current pose
 * and moves it out of the ground when asked. See {@link VehicleSimulation#solveHardStops}.
 */
public interface HardStopSink {

    /** The body as it is now, including every push already applied this step. */
    BodyState body();

    /**
     * Moves the body so the body point {@code worldPoint} goes {@code depth} metres along the unit
     * {@code worldNormal}, splitting the move between translation and rotation by the body's mass and inertia as a
     * frictionless contact against immovable ground would, and removes the velocity of that point into the ground.
     */
    void push(Vector3dc worldPoint, Vector3dc worldNormal, double depth);
}
