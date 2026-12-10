package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The rigid body a car rides on, as the simulation reads it: pose, velocities, centre of mass and mass. Filled by
 * whichever physics backend moves the body ({@link RigidBody} or another).
 */
public final class BodyState {

    /** The body's origin, world. */
    public final Vector3d position = new Vector3d();
    /** Local to world, unit length. */
    public final Quaterniond rotation = new Quaterniond();
    /** Velocity of the centre of mass, world, m/s. */
    public final Vector3d linearVelocity = new Vector3d();
    /** World, rad/s, right-handed. */
    public final Vector3d angularVelocity = new Vector3d();
    /** Centre of mass, body-local. */
    public final Vector3d centerOfMass = new Vector3d();
    public double mass = 1;

    public Vector3d toWorldPoint(Vector3dc local, Vector3d dest) {
        rotation.transform(local, dest);
        return dest.add(position);
    }

    public Vector3d toWorldVector(Vector3dc local, Vector3d dest) {
        return rotation.transform(local, dest);
    }

    public Vector3d toLocalVector(Vector3dc world, Vector3d dest) {
        return rotation.transformInverse(world, dest);
    }

    public Vector3d centerOfMassWorld(Vector3d dest) {
        return toWorldPoint(centerOfMass, dest);
    }

    /** Velocity of the body material at {@code worldPoint}: v + w x (p - com). */
    public Vector3d velocityAt(Vector3dc worldPoint, Vector3d dest) {
        Vector3d com = centerOfMassWorld(new Vector3d());
        worldPoint.sub(com, com);
        angularVelocity.cross(com, dest);
        return dest.add(linearVelocity);
    }

    public Vector3d forward(Vector3d dest) {
        return rotation.transform(dest.set(0, 0, 1));
    }

    public Vector3d up(Vector3d dest) {
        return rotation.transform(dest.set(0, 1, 0));
    }

    public Vector3d right(Vector3d dest) {
        return rotation.transform(dest.set(-1, 0, 0));
    }

    public void copyFrom(BodyState o) {
        position.set(o.position);
        rotation.set(o.rotation);
        linearVelocity.set(o.linearVelocity);
        angularVelocity.set(o.angularVelocity);
        centerOfMass.set(o.centerOfMass);
        mass = o.mass;
    }
}
