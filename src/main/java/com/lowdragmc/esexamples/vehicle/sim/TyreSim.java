package com.lowdragmc.esexamples.vehicle.sim;

/**
 * One wheel's tyre for one step: the grip its load gives, how drive and brake torque use it, the sideways force from
 * slip, the friction circle, and the wheel's spin.
 *
 * @implNote Unreal {@code FSimpleWheelSim::Simulate}, WheelSystem.cpp:54-247, line by line. Inputs are the
 *     {@link WheelState} fields Unreal sets before calling it: torques, {@code load}, ground speeds in the wheel's
 *     frame, surface friction, {@code inContact} and mass per wheel.
 */
public final class TyreSim {

    /** Share of the speed a brake or the sideways grip may cancel in one step. */
    static final double K = 0.4;
    /** How close ABS and traction control get to the grip limit. */
    static final double ABS_TCS_SCALING = 0.98;
    /** Below this ground speed ABS works but is not reported active. Unreal 5 cm/s. */
    static final double ABS_GRIP_THRESHOLD_SPEED = 0.05;
    /** Below this sideways speed the slip angle is 0. Unreal 0.05 cm/s (VehicleUtility.h:150). */
    static final double LATERAL_SPEED_THRESHOLD = 0.0005;
    /** Squared force under which the friction circle is skipped. Unreal 0.05 in (kg cm/s^2)^2. */
    static final double FRICTION_CIRCLE_MIN_SQUARED = 0.05 * 1e-4;

    private TyreSim() {}

    /**
     * A wheel's lateral slip graph as the simulation reads it: sampled over 0..its last key
     * (ChaosVehicleWheel.h:365-377), in newtons; empty when the wheel uses its cornering stiffness instead.
     */
    public static Curves.Graph slipGraph(WheelSetup s) {
        return Curves.graph(s.lateralSlipGraph, 1f);
    }

    /** @param slipGraph the wheel's {@link #slipGraph} */
    public static void simulate(WheelSetup s, Curves.Graph slipGraph, WheelState w, double dt) {
        double re = s.wheelRadius;
        double inertia = 0.5 * s.wheelMass * re * re;
        w.slipAngle = slipAngle(w.groundSpeedLat, w.groundSpeedLong);

        switch (s.externalTorqueCombineMethod) {
            case OVERRIDE -> {
                w.driveTorque = w.externalDriveTorque;
                w.brakeTorque = w.externalBrakeTorque;
            }
            case ADDITIVE -> {
                w.driveTorque += w.externalDriveTorque;
                w.brakeTorque += w.externalBrakeTorque;
                w.externalDriveTorque = 0;
                w.externalBrakeTorque = 0;
            }
            case NONE -> {
            }
        }

        double driveForce = w.driveTorque / re;
        double brakeForce = w.brakeTorque / re;
        w.availableGrip = w.load * w.surfaceFriction * s.frictionForceMultiplier;

        double longitudinal = 0;
        double lateral = 0;
        double excessTorque = 0;
        boolean braking = w.brakeTorque > Math.abs(w.driveTorque);
        boolean locked = false;
        w.absActivated = false;

        if (w.load > VehicleSimulation.SMALL_NUMBER) {
            if (s.absEnabled && braking && Math.abs(brakeForce) > w.availableGrip) {
                double sign = brakeForce > 0 ? 1 : -1;
                brakeForce = w.availableGrip * ABS_TCS_SCALING * sign;
                if (Math.abs(w.groundSpeedLong) > ABS_GRIP_THRESHOLD_SPEED) {
                    w.absActivated = true;
                }
            }
            if (Math.abs(driveForce) > w.availableGrip) {
                double signTorque = driveForce < 0 ? -1 : 1;
                excessTorque = (Math.abs(driveForce) - w.availableGrip) * re * signTorque;
                if (s.tractionControlEnabled && !braking) {
                    double sign = driveForce > 0 ? 1 : -1;
                    driveForce = w.availableGrip * ABS_TCS_SCALING * sign;
                }
            }
            if (braking) {
                double stop = w.massPerWheel * K * w.groundSpeedLong / dt;
                longitudinal = Math.max(-Math.abs(stop), Math.min(Math.abs(stop), brakeForce));
                if (w.groundSpeedLong > 0) {
                    longitudinal = -longitudinal;
                }
            } else {
                longitudinal = driveForce;
            }

            double stopLateral = -(w.massPerWheel * K * w.groundSpeedLat) / dt;
            // Unreal also computes an 8 degree clamp of the slip angle here and never uses it
            // (WheelSystem.cpp:155-156).
            if (slipGraph.isEmpty()) {
                lateral = Math.abs(w.slipAngle) * s.corneringStiffness;
            } else {
                lateral = slipGraph.evaluateY(Math.toDegrees(w.slipAngle)) * s.lateralSlipGraphMultiplier;
            }
            if (lateral > Math.abs(stopLateral)) {
                lateral = Math.abs(stopLateral);
            }
            if (w.groundSpeedLat > 0) {
                lateral = -lateral;
            }

            double lengthSquared = longitudinal * longitudinal + lateral * lateral;
            w.clipping = false;
            if (lengthSquared > FRICTION_CIRCLE_MIN_SQUARED) {
                double clip = w.availableGrip / Math.sqrt(lengthSquared);
                if (clip < 1) {
                    if (braking && !w.engineBraking) {
                        locked = true;
                    }
                    w.clipping = true;
                    longitudinal *= clip * s.sideSlipModifier;
                    lateral *= clip * s.sideSlipModifier;
                }
            }
        } else if (Math.abs(w.omega) < s.maxWheelspinRotation) {
            // In the air only the drive torque turns the wheel: the brake has nothing to act on here, so a wheel
            // spinning in the air keeps spinning under the brake. Unreal behaves the same; kept on purpose.
            excessTorque = w.driveTorque;
        }

        double slipOmega = excessTorque / inertia * dt;
        slipOmega = Math.max(-s.maxWheelspinRotation, Math.min(s.maxWheelspinRotation, slipOmega));

        if (locked) {
            w.omega *= 0.9;
        } else if (w.inContact) {
            double groundOmega = w.groundSpeedLong / Math.max(re, VehicleSimulation.KINDA_SMALL_NUMBER);
            w.omega += groundOmega - w.omega + slipOmega;
        } else {
            w.omega += slipOmega;
        }

        w.angularPosition += w.omega * dt;
        double turns = w.angularPosition / (2 * Math.PI);
        w.angularPosition = (turns - (long) turns) * 2 * Math.PI;

        if (w.inContact) {
            w.forceLong = longitudinal;
            w.forceLat = lateral;
        } else {
            w.forceLong = 0;
            w.forceLat = 0;
        }
    }

    /**
     * The angle between the wheel's heading and its travel, 0..pi/2, or 0 when the sideways speed is tiny.
     *
     * @implNote {@code FVehicleUtility::CalculateSlipAngle}, VehicleUtility.h:146-161.
     */
    public static double slipAngle(double lateral, double longitudinal) {
        if (Math.abs(lateral) <= LATERAL_SPEED_THRESHOLD) {
            return 0;
        }
        double value = Math.abs(Math.atan2(lateral, longitudinal));
        return value > Math.PI / 2 ? Math.PI - value : value;
    }

    /** Wheel surface speed minus ground speed. {@code GetSlipMagnitude}, WheelSystem.h:393-396. */
    public static double slipMagnitude(WheelSetup s, WheelState w) {
        return w.omega * s.wheelRadius - w.groundSpeedLong;
    }

    /** {@code IsSlipping}, WheelSystem.h:319-322. */
    public static boolean slipping(WheelSetup s, WheelState w) {
        return Math.abs(slipMagnitude(s, w)) > s.slipThreshold;
    }

    /** {@code IsSkidding}, WheelSystem.h:324-327. */
    public static boolean skidding(WheelSetup s, WheelState w) {
        return Math.abs(w.groundSpeedLat) > s.skidThreshold;
    }
}
