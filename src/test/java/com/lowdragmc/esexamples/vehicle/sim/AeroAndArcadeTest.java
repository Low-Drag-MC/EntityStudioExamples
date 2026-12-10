package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Air on the body, aerofoils, thrusters, and the arcade helpers. Body axes: +X left, +Y up, +Z forward. */
class AeroAndArcadeTest {

    private static final double EPS = 1e-9;

    @Test
    void chassisDragAndDownforceGrowWithSpeedSquared() {
        VehicleChassisSettings c = new VehicleChassisSettings();
        Vector3d f = Aerodynamics.chassisForce(c, 30, new Vector3d());
        double q = 0.5 * 1.225 * 900 * 1.8f * 1.4f;
        assertEquals(-q * 0.3f, f.z, 1e-6);
        assertEquals(-q * 0.3f, f.y, 1e-6);
        assertEquals(0, f.x, EPS);
    }

    @Test
    void reversingTurnsDownforceIntoLift() {
        VehicleChassisSettings c = new VehicleChassisSettings();
        Vector3d f = Aerodynamics.chassisForce(c, -30, new Vector3d());
        assertTrue(f.z > 0, "drag against the backward travel");
        assertTrue(f.y > 0, "lift");
    }

    @Test
    void spoilerPressesDownWithItsCamber() {
        AerofoilSetup a = new AerofoilSetup();
        a.area = 2;
        // air meets it head on: angle of attack 0, camber 3 of a 16 degree stall
        double[] aoa = new double[1];
        Vector3d f = Aerodynamics.aerofoilForce(a, new Vector3d(0, 0, 20), 0, aoa, new Vector3d());
        assertEquals(0, aoa[0], EPS);
        double q = 2 * 0.5 * 1.225 * 400;
        double lift = Math.sin(3 * Math.PI / 2 / 16) * 2;
        // the camber counts as control angle, which also widens the drag's divisor
        double drag = 0.05 + (3.0 / 19) * (3.0 / 19);
        assertEquals(-q * lift, f.y, 1e-6);
        assertEquals(-q * drag, f.z, 1e-6);
    }

    @Test
    void aerofoilPastTwiceItsStallMakesNoLift() {
        AerofoilSetup a = new AerofoilSetup();
        a.camber = 0;
        assertEquals(0, Aerodynamics.liftCoefficient(a, 33, 0), EPS);
        assertEquals(Math.sin(Math.PI / 2) * 2, Aerodynamics.liftCoefficient(a, 16, 0), EPS);
    }

    @Test
    void controlSurfacesTakeTheirInputs() {
        ControlInputs in = new ControlInputs();
        in.roll = 1;
        in.yaw = 0.5;
        in.pitch = -0.5;
        AerofoilSetup leftWing = new AerofoilSetup();
        leftWing.aerofoilType = AerofoilType.WING;
        leftWing.offset.set(2, 0, 0);
        leftWing.maxControlAngle = 10;
        AerofoilSetup rightWing = new AerofoilSetup();
        rightWing.aerofoilType = AerofoilType.WING;
        rightWing.offset.set(-2, 0, 0);
        rightWing.maxControlAngle = 10;
        AerofoilSetup rudder = new AerofoilSetup();
        rudder.aerofoilType = AerofoilType.RUDDER;
        rudder.maxControlAngle = 10;
        AerofoilSetup elevator = new AerofoilSetup();
        elevator.aerofoilType = AerofoilType.ELEVATOR;
        elevator.maxControlAngle = 10;
        assertEquals(10, Aerodynamics.controlSurfaceAngle(leftWing, in), EPS);
        assertEquals(-10, Aerodynamics.controlSurfaceAngle(rightWing, in), EPS);
        assertEquals(-5, Aerodynamics.controlSurfaceAngle(rudder, in), EPS);
        assertEquals(-5, Aerodynamics.controlSurfaceAngle(elevator, in), EPS);
        assertEquals(0, Aerodynamics.controlSurfaceAngle(new AerofoilSetup(), in), EPS);
    }

    @Test
    void thrusterPushesAlongItsAxisAtTheCentreOfMassHeight() {
        ThrusterSetup t = new ThrusterSetup();
        t.offset.set(0.5f, 1, -2);
        Vector3d f = Aerodynamics.thrustForce(t, 0.5, new Vector3d());
        assertEquals(0, f.x, EPS);
        assertEquals(0, f.y, EPS);
        assertEquals(500, f.z, EPS);
        assertEquals(1000, Aerodynamics.thrustForce(t, 3, new Vector3d()).z, EPS);
        Vector3d at = Aerodynamics.thrustLocation(t, new Vector3d(0.1, 0.3, 0.2), new Vector3d());
        assertEquals(0.6, at.x, 1e-6);
        assertEquals(1, at.y, 1e-6);
        assertEquals(-1.8, at.z, 1e-6);
    }

    private static BodyState level() {
        return new BodyState();
    }

    private static VehicleArcadeSettings torqueOnly(float yaw, float pitch, float roll) {
        VehicleArcadeSettings s = new VehicleArcadeSettings();
        s.torqueControl.enabled = true;
        s.torqueControl.yawTorqueScaling = yaw;
        s.torqueControl.pitchTorqueScaling = pitch;
        s.torqueControl.rollTorqueScaling = roll;
        s.torqueControl.rotationDamping = 0;
        return s;
    }

    /** How a body point at {@code r} starts moving under angular acceleration {@code alpha}. */
    private static Vector3d pointAcceleration(Vector3d alpha, Vector3d r) {
        return new Vector3d(alpha).cross(r);
    }

    @Test
    void positiveYawTurnsTheNoseRight() {
        ControlInputs in = new ControlInputs();
        in.yaw = 1;
        Vector3d alpha = ArcadeControl.angularAcceleration(torqueOnly(2, 0, 0), in, level(), new Vector3d(0, 1, 0),
                0, true, 1 / 60.0, new Vector3d());
        assertEquals(2, alpha.length(), EPS);
        Vector3d nose = pointAcceleration(alpha, new Vector3d(0, 0, 1));
        assertEquals(2, nose.dot(new Vector3d(-1, 0, 0)), EPS);
    }

    @Test
    void positivePitchDipsTheNose() {
        ControlInputs in = new ControlInputs();
        in.pitch = 1;
        Vector3d alpha = ArcadeControl.angularAcceleration(torqueOnly(0, 3, 0), in, level(), new Vector3d(0, 1, 0),
                0, true, 1 / 60.0, new Vector3d());
        Vector3d nose = pointAcceleration(alpha, new Vector3d(0, 0, 1));
        assertEquals(-3, nose.y, EPS);
    }

    @Test
    void positiveRollDipsTheRightSide() {
        ControlInputs in = new ControlInputs();
        in.roll = 1;
        Vector3d alpha = ArcadeControl.angularAcceleration(torqueOnly(0, 0, 4), in, level(), new Vector3d(0, 1, 0),
                0, true, 1 / 60.0, new Vector3d());
        Vector3d rightSide = pointAcceleration(alpha, new Vector3d(-1, 0, 0));
        assertEquals(-4, rightSide.y, EPS);
    }

    @Test
    void torqueControlDampsSpin() {
        VehicleArcadeSettings s = torqueOnly(0, 0, 0);
        s.torqueControl.rotationDamping = 0.5f;
        BodyState body = level();
        body.angularVelocity.set(0, 2, 0);
        Vector3d alpha = ArcadeControl.angularAcceleration(s, new ControlInputs(), body, new Vector3d(0, 1, 0), 0,
                true, 1 / 60.0, new Vector3d());
        assertEquals(0, alpha.x, EPS);
        assertEquals(-1, alpha.y, EPS);
        assertEquals(0, alpha.z, EPS);
    }

    @Test
    void targetRotationPullsATiltedBodyUpright() {
        VehicleArcadeSettings s = new VehicleArcadeSettings();
        s.targetRotationControl.enabled = true;
        s.targetRotationControl.rotationStiffness = 10;
        s.targetRotationControl.rotationDamping = 0;
        s.targetRotationControl.maxAccel = 100;
        s.targetRotationControl.autoCentreRollStrength = 1;
        s.targetRotationControl.autoCentrePitchStrength = 1;
        s.targetRotationControl.autoCentreYawStrength = 1;
        BodyState body = level();
        double tilt = Math.toRadians(10);
        body.rotation.rotationZ(tilt);
        Vector3d alpha = ArcadeControl.angularAcceleration(s, new ControlInputs(), body, new Vector3d(0, 1, 0), 0,
                true, 1 / 60.0, new Vector3d());
        assertEquals(tilt * 10, alpha.length(), 1e-9);
        Vector3d up = body.up(new Vector3d());
        // the body's up axis starts moving toward world up
        assertTrue(pointAcceleration(alpha, up).y > 0);
    }

    @Test
    void targetRotationWorksWithoutTorqueControl() {
        VehicleArcadeSettings s = new VehicleArcadeSettings();
        s.targetRotationControl.enabled = true;
        s.targetRotationControl.rotationStiffness = 10;
        s.targetRotationControl.maxAccel = 100;
        s.targetRotationControl.autoCentrePitchStrength = 1;
        BodyState body = level();
        body.rotation.rotationX(Math.toRadians(-20));
        Vector3d alpha = ArcadeControl.angularAcceleration(s, new ControlInputs(), body, new Vector3d(0, 1, 0), 0,
                true, 1 / 60.0, new Vector3d());
        assertTrue(alpha.length() > 0);
    }

    @Test
    void stabiliseCancelsVelocity() {
        VehicleArcadeSettings.StabilizeControl s = new VehicleArcadeSettings.StabilizeControl();
        s.altitudeHoldZ = 4;
        s.positionHoldXY = 8;
        Vector3d f = ArcadeControl.stabilizeForce(s, new Vector3d(3, -2, 1), new Vector3d(0, 1, 0), 1 / 60.0,
                new Vector3d());
        assertEquals(-8 * 3 * 60, f.x, 1e-9);
        assertEquals(4 * 2 * 60, f.y, 1e-9);
        assertEquals(-8 * 1 * 60, f.z, 1e-9);
    }
}
