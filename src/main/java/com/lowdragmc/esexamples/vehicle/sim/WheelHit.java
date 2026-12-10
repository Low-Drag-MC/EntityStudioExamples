package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * What one wheel's probe found this step.
 *
 * @implNote The fields of Unreal's {@code FHitResult} the vehicle reads. {@link #distance} keeps Unreal's meaning, the
 *     distance from Unreal's own trace start ({@link WheelProbe}) even when our probe started higher to see a step, so
 *     it can be negative.
 */
public final class WheelHit {

    public boolean blockingHit;
    /** The point on the ground touched, world. */
    public final Vector3d impactPoint = new Vector3d();
    /** The ground's normal there, world, unit length. */
    public final Vector3d normal = new Vector3d(0, 1, 0);
    /** Where the probe stopped: the sphere's centre for a sphere, the impact point for a ray. World. */
    public final Vector3d location = new Vector3d();
    /** Where the wheel centre would rest on this contact: the suspension's hard-stop target. World. */
    public final Vector3d target = new Vector3d();
    /** Along the probe from Unreal's trace start to {@link #location}, metres; negative above that start. */
    public double distance;
    /** Friction of the surface touched; 1 is the neutral value the tyre tuning assumes unless the caller says other. */
    public double friction = 1;

    public void reset() {
        blockingHit = false;
        impactPoint.zero();
        normal.set(0, 1, 0);
        location.zero();
        target.zero();
        distance = 0;
        friction = 1;
    }

    public void copyFrom(WheelHit other) {
        blockingHit = other.blockingHit;
        impactPoint.set(other.impactPoint);
        normal.set(other.normal);
        location.set(other.location);
        target.set(other.target);
        distance = other.distance;
        friction = other.friction;
    }
}
