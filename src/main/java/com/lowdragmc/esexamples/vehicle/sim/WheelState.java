package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * Everything about one wheel that carries from one step to the next, plus what its last step produced.
 *
 * @implNote The state of Unreal's {@code FSimpleWheelSim} (WheelSystem.cpp:12-50) and {@code FSimpleSuspensionSim}
 *     (SuspensionSystem.h:103-119), with their initial values.
 */
public final class WheelState {

    // tyre
    /** Spin, rad/s; positive rolls the car forward. */
    public double omega;
    /** Rotation about the axle, radians in (-2pi, 2pi). */
    public double angularPosition;
    /** Degrees; positive turns the wheel to the right. */
    public double steeringAngle;
    public double driveTorque;
    public double brakeTorque;
    public boolean engineBraking;
    /**
     * Drive torque set by gameplay, N*m; how it mixes is {@link WheelSetup#externalTorqueCombineMethod}. Stays until
     * changed, except under {@link TorqueCombineMethod#ADDITIVE}, which clears it after one step.
     */
    public double externalDriveTorque;
    /** Brake torque set by gameplay, N*m; see {@link #externalDriveTorque}. */
    public double externalBrakeTorque;
    /** Force pressing the tyre into the ground, N. */
    public double load;
    public double surfaceFriction = 1;
    public double massPerWheel = 250;
    /** Ground speed along the wheel's rolling direction, m/s. */
    public double groundSpeedLong;
    /** Ground speed toward the wheel's right, m/s. */
    public double groundSpeedLat;
    /** The tyre carries load (after the suspension step) or, before it, the probe hit something. */
    public boolean inContact;
    /** Radians, 0..pi/2. */
    public double slipAngle;
    public boolean absActivated;
    public boolean clipping;
    public double availableGrip;
    /** Friction force along the wheel's rolling direction, N. */
    public double forceLong;
    /** Friction force toward the wheel's right, N. */
    public double forceLat;

    // suspension
    /** How far below its highest point the wheel sits, metres, 0..max length (more for a sphere probe). */
    public double displacementInput;
    /** Spring compression measured from full droop, metres. */
    public double springDisplacement;
    public double lastDisplacement;
    /** Spring plus damper force of the last simulated step, N. */
    public double suspensionForce;
    public final double[] averaging = new double[SuspensionSim.MAX_SMOOTHING];
    public int averagingCount;
    public int averagingNum;
    /** Wheel centre above its resting position, metres, as of the last step (smoothed when smoothing is on). */
    public double suspensionOffset;

    // probe and frame
    public final WheelHit hit = new WheelHit();
    /** Velocity of the body at the wheel's resting position, world, m/s. */
    public final Vector3d worldVelocity = new Vector3d();

    public void reset() {
        omega = 0;
        angularPosition = 0;
        steeringAngle = 0;
        driveTorque = 0;
        brakeTorque = 0;
        engineBraking = false;
        externalDriveTorque = 0;
        externalBrakeTorque = 0;
        load = 0;
        surfaceFriction = 1;
        massPerWheel = 250;
        groundSpeedLong = 0;
        groundSpeedLat = 0;
        inContact = false;
        slipAngle = 0;
        absActivated = false;
        clipping = false;
        availableGrip = 0;
        forceLong = 0;
        forceLat = 0;
        displacementInput = 0;
        springDisplacement = 0;
        lastDisplacement = 0;
        suspensionForce = 0;
        java.util.Arrays.fill(averaging, 0);
        averagingCount = 0;
        averagingNum = 0;
        suspensionOffset = 0;
        hit.reset();
        worldVelocity.zero();
    }

    public void copyFrom(WheelState o) {
        omega = o.omega;
        angularPosition = o.angularPosition;
        steeringAngle = o.steeringAngle;
        driveTorque = o.driveTorque;
        brakeTorque = o.brakeTorque;
        engineBraking = o.engineBraking;
        externalDriveTorque = o.externalDriveTorque;
        externalBrakeTorque = o.externalBrakeTorque;
        load = o.load;
        surfaceFriction = o.surfaceFriction;
        massPerWheel = o.massPerWheel;
        groundSpeedLong = o.groundSpeedLong;
        groundSpeedLat = o.groundSpeedLat;
        inContact = o.inContact;
        slipAngle = o.slipAngle;
        absActivated = o.absActivated;
        clipping = o.clipping;
        availableGrip = o.availableGrip;
        forceLong = o.forceLong;
        forceLat = o.forceLat;
        displacementInput = o.displacementInput;
        springDisplacement = o.springDisplacement;
        lastDisplacement = o.lastDisplacement;
        suspensionForce = o.suspensionForce;
        System.arraycopy(o.averaging, 0, averaging, 0, averaging.length);
        averagingCount = o.averagingCount;
        averagingNum = o.averagingNum;
        suspensionOffset = o.suspensionOffset;
        hit.copyFrom(o.hit);
        worldVelocity.set(o.worldVelocity);
    }

    /**
     * Whether the state that the next step reads agrees with {@code o} to within {@code tolerance} (absolute, in each
     * field's own unit). What a step only outputs (forces, slip angle, the probe hit) is not compared: it is rebuilt
     * from the rest before anything reads it.
     */
    public boolean matches(WheelState o, double tolerance) {
        if (engineBraking != o.engineBraking || inContact != o.inContact || averagingCount != o.averagingCount
                || averagingNum != o.averagingNum) {
            return false;
        }
        if (!near(omega, o.omega, tolerance) || !near(angularPosition, o.angularPosition, tolerance)
                || !near(steeringAngle, o.steeringAngle, tolerance) || !near(driveTorque, o.driveTorque, tolerance)
                || !near(brakeTorque, o.brakeTorque, tolerance)
                || !near(externalDriveTorque, o.externalDriveTorque, tolerance)
                || !near(externalBrakeTorque, o.externalBrakeTorque, tolerance) || !near(load, o.load, tolerance)
                || !near(surfaceFriction, o.surfaceFriction, tolerance)
                || !near(massPerWheel, o.massPerWheel, tolerance)
                || !near(groundSpeedLong, o.groundSpeedLong, tolerance)
                || !near(groundSpeedLat, o.groundSpeedLat, tolerance)
                || !near(displacementInput, o.displacementInput, tolerance)
                || !near(springDisplacement, o.springDisplacement, tolerance)
                || !near(lastDisplacement, o.lastDisplacement, tolerance)
                || !near(suspensionOffset, o.suspensionOffset, tolerance)) {
            return false;
        }
        for (int i = 0; i < averaging.length; i++) {
            if (!near(averaging[i], o.averaging[i], tolerance)) {
                return false;
            }
        }
        return true;
    }

    static boolean near(double a, double b, double tolerance) {
        return Math.abs(a - b) <= tolerance;
    }
}
