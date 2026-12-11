package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Mass, centre of mass and principal inertia of the car body: its rigid body's, as that body weighs its colliders, with
 * the car's mass, inertia scale and centre-of-mass override over them ({@link #over}).
 *
 * @implNote Unreal's car weighs the body it moves over again whenever that body is weighed
 *     ({@code UpdateMassProperties}, ChaosVehicleMovementComponent.cpp:1624-1648): its mass for the body's, the body's
 *     inertia times the ratio of the two and the car's inertia scale, the centre of mass at the override with the body's
 *     own offset added.
 */
public final class VehicleMassProperties {

    /** How far out the mass of a car not yet weighed is taken to be, metres: a ball this big. */
    private static final double UNWEIGHED_RADIUS = 1.0;

    public final double mass;
    /** Body-local. */
    public final Vector3d centerOfMass;
    /** Principal moments about the body-local x, y, z axes through the centre of mass, kg*m^2. */
    public final Vector3d inertia;

    public VehicleMassProperties(double mass, Vector3d centerOfMass, Vector3d inertia) {
        this.mass = mass;
        this.centerOfMass = centerOfMass;
        this.inertia = inertia;
    }

    /**
     * The car's, weighed over its body's {@code body} as {@code c} says, both in the car's frame; {@code nudge} the
     * body's own centre-of-mass offset, which an override is moved by as well.
     */
    public static VehicleMassProperties over(VehicleChassisSettings c, VehicleMassProperties body, Vector3dc nudge) {
        double ratio = body.mass > 0 ? c.mass / body.mass : 1.0;
        Vector3d inertia = new Vector3d(
                body.inertia.x * c.inertiaTensorScale.x * ratio,
                body.inertia.y * c.inertiaTensorScale.y * ratio,
                body.inertia.z * c.inertiaTensorScale.z * ratio);
        Vector3d com = c.centerOfMassOverrideEnabled
                ? new Vector3d(c.centerOfMassOverride.x, c.centerOfMassOverride.y, c.centerOfMassOverride.z).add(nudge)
                : new Vector3d(body.centerOfMass);
        return new VehicleMassProperties(c.mass, com, inertia);
    }

    /**
     * A car whose body has not been weighed: its mass as a ball of {@link #UNWEIGHED_RADIUS}, its centre of mass where
     * the override puts it or at its origin. A car the game runs is weighed by its rigid body before each of its ticks.
     */
    public static VehicleMassProperties unweighed(VehicleChassisSettings c) {
        double moment = 0.4 * c.mass * UNWEIGHED_RADIUS * UNWEIGHED_RADIUS;
        Vector3d com = c.centerOfMassOverrideEnabled
                ? new Vector3d(c.centerOfMassOverride.x, c.centerOfMassOverride.y, c.centerOfMassOverride.z)
                : new Vector3d();
        return new VehicleMassProperties(c.mass, com, new Vector3d(moment));
    }
}
