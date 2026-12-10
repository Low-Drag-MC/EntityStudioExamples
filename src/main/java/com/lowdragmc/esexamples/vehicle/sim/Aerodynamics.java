package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * Air on the body: the chassis' drag and downforce, each aerofoil's lift and drag, and the thrusters.
 *
 * @implNote Unreal {@code FSimpleAerodynamicsSim} (AerodynamicsSystem.cpp:12-29), {@code FAerofoil}
 *     (AerofoilSystem.cpp:22-132) and {@code FSimpleThrustSim} (ThrustSystem.cpp:25-47), as applied by
 *     {@code ApplyAerodynamics}, {@code ApplyAerofoilForces} and {@code ApplyThrustForces}
 *     (ChaosVehicleMovementComponent.cpp:286-379).
 */
public final class Aerodynamics {

    /** kg/m^3; Unreal's {@code RealWorldConsts::AirDensity()}. */
    public static final double AIR_DENSITY = 1.225;

    private Aerodynamics() {}

    /**
     * The chassis' drag along the body's forward axis and downforce along its up axis, body-local, for a forward speed
     * in m/s. Both oppose the direction of travel, so reversing turns the downforce into lift; Unreal does the same.
     *
     * @implNote {@code GetCombinedForces}, AerodynamicsSystem.cpp:22-29, with the drag area of
     *     ChaosVehicleMovementComponent.cpp:1653.
     */
    public static Vector3d chassisForce(VehicleChassisSettings c, double forwardSpeed, Vector3d dest) {
        double area = (double) c.chassisWidth * c.chassisHeight;
        double sign = forwardSpeed < 0 ? 1 : -1;
        double common = AIR_DENSITY * forwardSpeed * forwardSpeed * sign;
        double drag = 0.5 * area * c.dragCoefficient * common;
        double lift = 0.5 * area * c.downforceCoefficient * common;
        return dest.set(0, lift, drag);
    }

    /**
     * Where an aerofoil's force acts, body-local: its offset, moved along the body's forward axis for a wing by where
     * its centre of lift sits at this angle of attack.
     *
     * @implNote {@code GetCenterOfLiftOffset} and {@code CalcCentreOfLift}, AerofoilSystem.cpp:57-97.
     */
    public static Vector3d centreOfLift(AerofoilSetup a, double angleOfAttack, Vector3d dest) {
        double forward = 0;
        if (a.aerofoilType == AerofoilType.WING) {
            double centre;
            if (angleOfAttack > a.stallAngle) {
                centre = (angleOfAttack - a.stallAngle) * 10.0 + 20.0;
            } else {
                centre = (a.stallAngle - angleOfAttack) * 20.0 / a.stallAngle + 20.0;
            }
            forward = (centre - 50.0) / 100.0;
        }
        return dest.set(a.offset.x, a.offset.y, a.offset.z + forward);
    }

    /**
     * An aerofoil's force, body-local, for the air velocity at it (body-local, m/s) and its control surface angle in
     * degrees. Writes the angle of attack in degrees to {@code angleOfAttackOut[0]}.
     *
     * @implNote {@code GetForce}, AerofoilSystem.cpp:99-132; the ceilings the commented-out altitude code would read
     *     are not used.
     */
    public static Vector3d aerofoilForce(AerofoilSetup a, Vector3d localVelocity, double controlSurfaceAngle,
            double[] angleOfAttackOut, Vector3d dest) {
        dest.zero();
        double speedSquared = localVelocity.lengthSquared();
        angleOfAttackOut[0] = 0;
        if (speedSquared < VehicleSimulation.SMALL_NUMBER) {
            return dest;
        }
        Vector3d airflow = new Vector3d(localVelocity).negate().normalize();
        Vector3d up = new Vector3d(a.upAxis.x, a.upAxis.y, a.upAxis.z);
        double aoa = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, up.dot(airflow)))));
        angleOfAttackOut[0] = aoa;
        double totalControl = controlSurfaceAngle + a.camber;
        double common = a.area * 0.5 * AIR_DENSITY * speedSquared;
        double lift = liftCoefficient(a, aoa, totalControl) * a.liftMultiplier;
        double drag = dragCoefficient(a, aoa, totalControl) * a.dragMultiplier;
        return dest.set(up.mul(common * lift)).add(airflow.mul(common * drag));
    }

    /** {@code CalcLiftCoefficient}, AerofoilSystem.cpp:28-39. */
    static double liftCoefficient(AerofoilSetup a, double angleOfAttack, double controlAngle) {
        double total = angleOfAttack + controlAngle;
        if (Math.abs(total) > a.stallAngle * 2.0) {
            return 0;
        }
        return Math.sin(total * (Math.PI * 0.5) / a.stallAngle) * 2.0;
    }

    /** {@code CalcDragCoefficient}, AerofoilSystem.cpp:41-55. */
    static double dragCoefficient(AerofoilSetup a, double angleOfAttack, double controlAngle) {
        if (angleOfAttack > 90) {
            angleOfAttack = 180 - angleOfAttack;
        }
        if (angleOfAttack < -90) {
            angleOfAttack = -180 - angleOfAttack;
        }
        double value = (angleOfAttack + controlAngle) / (a.stallAngle + Math.abs(controlAngle));
        return 0.05 + value * value;
    }

    /**
     * The control surface angle, degrees, each aerofoil type takes from the inputs: a rudder from yaw (reversed), an
     * elevator from pitch, a wing from roll, reversed on the right side. A fixed aerofoil has none.
     *
     * @implNote {@code UChaosVehicleSimulation::ApplyInput}, ChaosVehicleMovementComponent.cpp:212-238. Unreal tests
     *     the wing's side with {@code Offset.Y < 0}, its left; that is {@code offset.x > 0} here.
     */
    public static double controlSurfaceAngle(AerofoilSetup a, ControlInputs in) {
        double input = switch (a.aerofoilType) {
            case RUDDER -> -in.yaw;
            case ELEVATOR -> in.pitch;
            case WING -> a.offset.x > 0 ? in.roll : -in.roll;
            case FIXED -> 0;
        };
        return input * a.maxControlAngle;
    }

    /**
     * A thruster's force, body-local: its axis times the throttle (clamped to -1..1) times its maximum force.
     *
     * @implNote {@code FSimpleThrustSim::Simulate}, ThrustSystem.cpp:37-47.
     */
    public static Vector3d thrustForce(ThrusterSetup t, double throttle, Vector3d dest) {
        double clamped = Math.max(-1, Math.min(1, throttle));
        return dest.set(t.thrustAxis.x, t.thrustAxis.y, t.thrustAxis.z).mul(clamped * t.maxThrustForce);
    }

    /**
     * Where a thruster's force acts, body-local: its offset plus the centre of mass with its vertical part removed.
     *
     * @implNote ChaosVehicleMovementComponent.cpp:365-373 ({@code COM_Offset.Z = 0}).
     */
    public static Vector3d thrustLocation(ThrusterSetup t, Vector3d centerOfMass, Vector3d dest) {
        return dest.set(t.offset.x + centerOfMass.x, t.offset.y, t.offset.z + centerOfMass.z);
    }
}
