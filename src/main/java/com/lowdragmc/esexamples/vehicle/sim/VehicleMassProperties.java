package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * Mass, centre of mass and principal inertia of the car body, from the chassis settings: a solid box of the chassis'
 * width, height and length, scaled per axis by the inertia scale.
 *
 * @implNote Unreal takes the inertia and centre of mass from the body's collision shapes, then applies the mass, the
 *     inertia scale and the centre-of-mass override ({@code UpdateMassProperties}, ChaosVehicleMovementComponent.cpp:
 *     1624-1648). With no collision shapes to read, a box stands in; without an override the centre of mass is the
 *     body's origin.
 */
public final class VehicleMassProperties {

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

    public static VehicleMassProperties of(VehicleChassisSettings c) {
        double m = c.mass;
        double w = c.chassisWidth;
        double h = c.chassisHeight;
        double l = c.chassisLength;
        Vector3d inertia = new Vector3d(
                m / 12.0 * (h * h + l * l) * c.inertiaTensorScale.x,
                m / 12.0 * (w * w + l * l) * c.inertiaTensorScale.y,
                m / 12.0 * (w * w + h * h) * c.inertiaTensorScale.z);
        Vector3d com = c.centerOfMassOverrideEnabled
                ? new Vector3d(c.centerOfMassOverride.x, c.centerOfMassOverride.y, c.centerOfMassOverride.z)
                : new Vector3d();
        return new VehicleMassProperties(m, com, inertia);
    }
}
