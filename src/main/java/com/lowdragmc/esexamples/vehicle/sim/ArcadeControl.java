package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The arcade helpers: an angular acceleration turning the body from the pitch, roll and yaw inputs and pulling it
 * upright, and a force cancelling its velocity.
 *
 * @implNote {@code ApplyTorqueControl}, ChaosVehicleMovementComponent.cpp:381-495. Unreal's axes mirror ours (see the
 *     package notes), so its torque terms built as "axis times input" change sign here, while the self-righting term,
 *     built from a cross product, does not.
 */
public final class ArcadeControl {

    private ArcadeControl() {}

    /**
     * The angular acceleration, world, rad/s^2, of the target-rotation and torque-control helpers.
     *
     * @param worldUp unit vector against gravity
     * @param firstWheelInContact whether wheel 0's probe hit something this step, for roll-versus-speed
     */
    public static Vector3d angularAcceleration(VehicleArcadeSettings s, ControlInputs in, BodyState body,
            Vector3dc worldUp, double forwardSpeed, boolean firstWheelInContact, double dt, Vector3d dest) {
        dest.zero();
        Vector3d forward = body.forward(new Vector3d());
        Vector3d right = body.right(new Vector3d());
        Vector3d up = body.up(new Vector3d());
        Vector3d omega = body.angularVelocity;

        // Unreal runs this block only when torque control is enabled (ChaosVehicleMovementComponent.cpp:393), so
        // target rotation could not be used on its own; here it is gated by its own switch instead.
        VehicleArcadeSettings.TargetRotationControl t = s.targetRotationControl;
        if (t.enabled) {
            double rollMax = Math.toRadians(t.rollMaxAngle);
            double pitchMax = Math.toRadians(t.pitchMaxAngle);
            double speed = Math.min(forwardSpeed, 20.0);
            double targetRoll = 0;
            if (t.rollVsSpeedEnabled) {
                if (firstWheelInContact) {
                    targetRoll = in.steering * t.rollControlScaling * (speed * speed) * dt * 60.0;
                }
            } else {
                targetRoll = in.steering * t.rollControlScaling;
            }
            double roll = Math.max(Math.min(targetRoll, rollMax), -rollMax);
            double pitch = Math.max(Math.min(in.pitch * t.pitchControlScaling, pitchMax), -pitchMax);
            Vector3d targetUp = new Vector3d(worldUp)
                    .fma(roll, right)
                    .fma(pitch, forward)
                    .normalize();
            Vector3d torque = turnToward(targetUp, up, omega, t.rotationStiffness, t.rotationDamping, t.maxAccel);
            double rollPart = torque.dot(forward);
            double pitchPart = torque.dot(right);
            double yawPart = torque.dot(up);
            dest.fma(rollPart * t.autoCentreRollStrength, forward)
                    .fma(yawPart * t.autoCentreYawStrength, up)
                    .fma(pitchPart * t.autoCentrePitchStrength, right);
        }

        VehicleArcadeSettings.TorqueControl c = s.torqueControl;
        if (c.enabled) {
            dest.fma(in.roll * c.rollTorqueScaling, forward);
            dest.fma(-in.pitch * c.pitchTorqueScaling, right);
            dest.fma(-in.yaw * c.yawTorqueScaling, up);
            dest.fma(-in.roll * c.yawFromRollTorqueScaling, up);
            dest.fma(-c.rotationDamping, omega);
        }
        return dest;
    }

    /**
     * Angular acceleration turning {@code currentUp} toward {@code targetUp}: stiffness times the angle between them,
     * less damping times the spin about the turning axis, clamped to the max.
     *
     * @implNote The {@code ComputeTorque} lambda, ChaosVehicleMovementComponent.cpp:397-406, with
     *     {@code FQuat::FindBetweenNormals}. When the two are already aligned Unreal's rotation axis falls back to its
     *     X axis; the same fallback here is world X.
     */
    static Vector3d turnToward(Vector3dc targetUp, Vector3dc currentUp, Vector3dc omega, double stiffness,
            double damping, double maxAccel) {
        Quaterniond between = new Quaterniond().rotationTo(currentUp, targetUp);
        Vector3d axis = new Vector3d(between.x, between.y, between.z);
        double sinHalf = axis.length();
        double angle;
        if (sinHalf < VehicleSimulation.SMALL_NUMBER) {
            axis.set(1, 0, 0);
            angle = 0;
        } else {
            axis.div(sinHalf);
            angle = 2 * Math.atan2(sinHalf, Math.abs(between.w));
            if (between.w < 0) {
                axis.negate();
            }
        }
        double strength = angle * stiffness - omega.dot(axis) * damping;
        strength = Math.max(-maxAccel, Math.min(maxAccel, strength));
        return axis.mul(strength);
    }

    /**
     * The force, world, N, that cancels the body's velocity: vertical to hold height, horizontal to hold position.
     * Not scaled by mass, as in Unreal.
     *
     * @implNote ChaosVehicleMovementComponent.cpp:470-494. Unreal's "Z" is world up here, its "X/Y" the horizontal
     *     part of the velocity.
     */
    public static Vector3d stabilizeForce(VehicleArcadeSettings.StabilizeControl s, Vector3dc velocity,
            Vector3dc worldUp, double dt, Vector3d dest) {
        double vertical = velocity.dot(worldUp);
        Vector3d horizontal = new Vector3d(velocity).fma(-vertical, worldUp);
        dest.set(worldUp).mul(-s.altitudeHoldZ * vertical / dt);
        return dest.fma(-s.positionHoldXY / dt, horizontal);
    }
}
