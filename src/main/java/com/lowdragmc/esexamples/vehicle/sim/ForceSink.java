package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3dc;

/**
 * Receives what one {@link VehicleSimulation#step} pushes on the body, all world-space, for the caller's physics to
 * apply over that step. The vectors are reused by the simulation: copy, do not keep.
 */
public interface ForceSink {

    /** A force in newtons acting at a world point. */
    void addForceAtPoint(Vector3dc force, Vector3dc worldPoint);

    /** A force in newtons through the centre of mass. */
    void addForce(Vector3dc force);

    /** A torque in newton-metres. */
    void addTorque(Vector3dc torque);
}
