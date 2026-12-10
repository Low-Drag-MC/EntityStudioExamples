package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * What gameplay and visuals read about one wheel after a step: contact, suspension, slip and skid, torques, and the
 * values that place and spin the wheel model.
 *
 * @implNote Unreal {@code FWheelStatus} (filled in {@code FillWheelOutputState},
 *     ChaosWheeledVehicleMovementComponent.cpp:2239-2281) plus the per-wheel values of {@code FWheelsOutput}
 *     (ChaosWheeledVehicleMovementComponent.cpp:1068-1102) a wheel model needs.
 */
public final class WheelStatus {

    /** The probe hit something this step. */
    public boolean inContact;
    public final Vector3d contactPoint = new Vector3d();
    public final Vector3d hitLocation = new Vector3d();
    /** Friction of the surface under the wheel. */
    public double surfaceFriction;
    /** 0 = fully raised, 1 = fully dropped. */
    public double normalizedSuspensionLength;
    public double springForce;
    /** Radians. */
    public double slipAngle;
    public boolean slipping;
    /** Wheel surface speed minus ground speed, m/s. */
    public double slipMagnitude;
    public boolean skidding;
    /** Sideways ground speed, m/s. */
    public double skidMagnitude;
    /** Direction of the wheel's travel while skidding, zero otherwise. */
    public final Vector3d skidNormal = new Vector3d();
    public double driveTorque;
    public double brakeTorque;
    public boolean absActivated;
    /** Degrees, positive to the right. */
    public double steeringAngle;
    public double angularPosition;
    public double angularVelocity;
    /** Wheel centre above its resting position, metres. */
    public double suspensionOffset;
    public double wheelRadius;

    /** A wheel in the air with everything at rest. */
    public WheelStatus reset() {
        inContact = false;
        contactPoint.zero();
        hitLocation.zero();
        surfaceFriction = 0;
        normalizedSuspensionLength = 0;
        springForce = 0;
        slipAngle = 0;
        slipping = false;
        slipMagnitude = 0;
        skidding = false;
        skidMagnitude = 0;
        skidNormal.zero();
        driveTorque = 0;
        brakeTorque = 0;
        absActivated = false;
        steeringAngle = 0;
        angularPosition = 0;
        angularVelocity = 0;
        suspensionOffset = 0;
        wheelRadius = 0;
        return this;
    }
}
