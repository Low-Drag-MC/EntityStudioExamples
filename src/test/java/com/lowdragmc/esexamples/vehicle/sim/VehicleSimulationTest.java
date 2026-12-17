package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

/** The simulation's own logic: input processing, how inputs reach the wheels, the step's order, sleep, hard stops. */
class VehicleSimulationTest {

    private static final double DT = VehicleSimulation.STEP;
    private static final Vector3d GRAVITY = new Vector3d(0, -TestCars.G, 0);
    private static final BlockBoxes NOTHING = (a, b, c, d, e, f, v) -> {};

    private static final class Inputs {
        final VehicleSimulation sim;
        final VehicleState state;
        final BodyState body = new BodyState();
        final RawInputs raw = new RawInputs();
        final ControlInputs out = new ControlInputs();

        Inputs(VehicleConfig config) {
            sim = new VehicleSimulation(config);
            state = sim.newState();
        }

        void update() {
            sim.updateInputs(state, raw, body, GRAVITY, TestCars.TICK, out);
        }
    }

    @Test
    void inputsRiseAndFallAtTheirRates() {
        InputRate rate = new InputRate(6, 10, InputCurve.LINEAR);
        assertEquals(0.3, rate.interp(0.05, 0, 1), 1e-12);
        assertEquals(1, rate.interp(0.05, 0.9, 1), 1e-12);
        assertEquals(0.5, rate.interp(0.05, 1, 0), 1e-12);
        // reversing first falls back to 0 at the fall rate, then rises the other way
        assertEquals(0, rate.interp(0.05, 0.5, -1), 1e-12);
        assertEquals(-0.3, rate.interp(0.05, 0, -1), 1e-12);
    }

    @Test
    void responseCurves() {
        InputRate squared = new InputRate(5, 5, InputCurve.SQUARED);
        assertEquals(0.25, squared.apply(0.5), 1e-12);
        assertEquals(-0.25, squared.apply(-0.5), 1e-12);
        InputRate custom = new InputRate(5, 5, InputCurve.CUSTOM);
        assertEquals(0.4, custom.apply(0.4), 1e-12);
        custom.customCurve = Curves.of(0, 0, 0.5f, 0.8f, 1, 1);
        assertEquals(0.4, custom.apply(0.25), 1e-6);
        assertEquals(-0.9, custom.apply(-0.75), 1e-6);
    }

    @Test
    void throttleFromStandstillSelectsFirst() {
        Inputs in = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        in.raw.throttle = 1;
        in.update();
        assertEquals(1, in.state.currentGear);
        assertEquals(1, in.state.requestedGear);
        assertEquals(0.3, in.out.throttle, 1e-6);
        assertEquals(0, in.out.brake, 1e-12);
    }

    @Test
    void brakeAtStandstillReversesAndDrivesBackwards() {
        Inputs in = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        in.raw.brake = 1;
        in.update();
        assertEquals(-1, in.state.currentGear);
        assertEquals(0.3, in.out.throttle, 1e-6);
        assertEquals(0, in.out.brake, 1e-12);
    }

    @Test
    void brakeWhileRollingForwardBrakes() {
        Inputs in = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        in.raw.throttle = 1;
        in.update();
        in.body.linearVelocity.set(0, 0, 5);
        in.raw.throttle = 0;
        in.raw.brake = 1;
        in.update();
        assertEquals(1, in.state.currentGear);
        assertEquals(0.3, in.out.brake, 1e-6);
        // the throttle falls at 10 per second from 0.3
        assertEquals(0, in.out.throttle, 1e-12);
    }

    @Test
    void withoutReverseAsBrakeAStoppedCarHoldsItsBrake() {
        VehicleConfig config = TestCars.sportsCar(SweepShape.RAYCAST);
        config.input.reverseAsBrake = false;
        Inputs in = new Inputs(config);
        in.update();
        assertEquals(0.3, in.out.brake, 1e-6);
        in.body.linearVelocity.set(0, 0, 3);
        for (int i = 0; i < 10; i++) {
            in.update();
        }
        assertEquals(0, in.out.brake, 1e-12);
    }

    @Test
    void steeringGoesThroughItsSquaredCurve() {
        Inputs in = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        in.raw.steering = 1;
        for (int i = 0; i < 4; i++) {
            in.update();
        }
        // rises 2.5 per second: 0.5 after 0.2 s, squared
        assertEquals(0.25, in.out.steering, 1e-6);
    }

    /** One wheel under a 100 kg body; the floor at 0, the wheel's rest centre 0.2 below the origin. */
    private static VehicleConfig unicycle() {
        VehicleConfig c = new VehicleConfig();
        c.chassis.mass = 100;
        WheelSetup w = new WheelSetup();
        w.restPosition.set(0, -0.2f, 0);
        c.wheels.add(w);
        return c;
    }

    @Test
    void springPushesTheBodyAndSetsTheTyreLoad() {
        VehicleSimulation sim = new VehicleSimulation(unicycle());
        VehicleState st = sim.newState();
        BodyState body = new BodyState();
        body.mass = 100;
        // 5 cm into the spring: rest centre at 0.27, tyre needs 0.32
        body.position.set(0, 0.47, 0);
        ControlInputs in = new ControlInputs();
        st.wheels[0].lastDisplacement = 0.15;
        TestCars.RecordingSink sink = new TestCars.RecordingSink();
        sim.step(st, in, body, TestCars.floor(1), GRAVITY, DT, sink);

        TestCars.close(100, sim.sprungMass(0));
        TestCars.close(0.15 * 25000, st.wheels[0].suspensionForce);
        Vector3d[] spring = sink.pointForces.get(0);
        TestCars.close(0.15 * 25000, spring[0].y);
        assertEquals(0.27, spring[1].y, 1e-7);
        // half from the spring, half from the resting weight on it
        TestCars.close(0.5 * 3750 + 0.5 * 100 * TestCars.G, st.wheels[0].load);
        assertTrue(st.wheels[0].inContact);
        assertEquals(0.05, st.wheels[0].suspensionOffset, 1e-7);
    }

    @Test
    void theGroundNeverPullsTheBodyDown() {
        VehicleSimulation sim = new VehicleSimulation(unicycle());
        VehicleState st = sim.newState();
        BodyState body = new BodyState();
        body.mass = 100;
        // fully extended spring rebounding fast: spring 0.02 * 25000 = 500 N, damper far more the other way
        body.position.set(0, 0.6, 0);
        st.wheels[0].lastDisplacement = 0.18;
        TestCars.RecordingSink sink = new TestCars.RecordingSink();
        sim.step(st, new ControlInputs(), body, TestCars.floor(1), GRAVITY, DT, sink);
        assertTrue(st.wheels[0].suspensionForce < 0);
        assertTrue(sink.pointForces.isEmpty(), "no spring force and no tyre force");
        assertFalse(st.wheels[0].inContact);
        assertTrue(st.wheels[0].hit.blockingHit);
    }

    @Test
    void antiRollBarPushesAgainstTheLoadDifference() {
        VehicleConfig c = new VehicleConfig();
        c.chassis.mass = 200;
        for (float x : new float[] {0.8f, -0.8f}) {
            WheelSetup w = new WheelSetup();
            w.restPosition.set(x, -0.2f, 0);
            w.axleType = AxleType.FRONT;
            w.rollbarScaling = 0.5f;
            c.wheels.add(w);
        }
        VehicleSimulation sim = new VehicleSimulation(c);
        VehicleState st = sim.newState();
        BodyState body = new BodyState();
        body.mass = 200;
        body.position.set(0, 0.47, 0);
        st.wheels[0].lastDisplacement = 0.15;
        st.wheels[1].lastDisplacement = 0.15;
        // left wheel on a 2 cm plate
        BlockBoxes world = TestCars.floorWith(1, new double[] {0, 0, -1, 2, 0.02, 1});
        TestCars.RecordingSink sink = new TestCars.RecordingSink();
        sim.step(st, new ControlInputs(), body, world, GRAVITY, DT, sink);
        double left = st.wheels[0].load;
        double right = st.wheels[1].load;
        assertTrue(left > right);
        // two springs, then the bar's pair
        Vector3d leftBar = sink.pointForces.get(2)[0];
        Vector3d rightBar = sink.pointForces.get(3)[0];
        assertEquals((left - right) * 0.5, leftBar.y, 1e-6);
        assertEquals(-(left - right) * 0.5, rightBar.y, 1e-6);
    }

    /** The sports car up in the air with its rear wheels turning at the given speeds. */
    private static VehicleState airborne(VehicleSimulation sim, double rearLeft, double rearRight) {
        VehicleState st = sim.newState();
        TransmissionSim.setGear(sim.config().transmission, st, 1, true);
        st.wheels[2].omega = rearLeft;
        st.wheels[3].omega = rearRight;
        return st;
    }

    @Test
    void engineSpeedFollowsTheAverageOfTheDrivenWheels() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = airborne(sim, 10, 30);
        sim.step(st, new ControlInputs(), new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        // average wheel speed 20 rad/s through first gear and the final drive
        assertEquals(20 * 4.25f * 2.81f, st.engineTargetSpeed, 1e-3);
    }

    @Test
    void noGearChangeInTheAir() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = airborne(sim, 60, 60);
        st.engineOmega = 6500 * Math.PI / 30;
        st.engineRPM = 6500;
        sim.step(st, new ControlInputs(), new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertTrue(st.inAir);
        assertFalse(st.allowedToChangeGear);
        assertEquals(1, st.targetGear);
    }

    @Test
    void driveIsCutPastTheRevLimit() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        // 7000 RPM at the engine through 11.94:1 is 61.4 rad/s at the wheels
        VehicleState st = airborne(sim, 62, 62);
        st.engineRPM = 5000;
        ControlInputs in = new ControlInputs();
        in.throttle = 1;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(0, st.wheels[2].driveTorque, 1e-12);

        st = airborne(sim, 30, 30);
        st.engineRPM = 3000;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertTrue(st.wheels[2].driveTorque > 0);
    }

    @Test
    void throttleIsSquaredForTheEngine() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = airborne(sim, 0, 0);
        ControlInputs in = new ControlInputs();
        in.throttle = 0.5;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(0.25, st.engineThrottle, 1e-12);
    }

    @Test
    void brakesAndEngineBrakingReachTheWheels() {
        VehicleConfig config = TestCars.sportsCar(SweepShape.RAYCAST);
        config.wheels.get(3).affectedByBrake = false;
        VehicleSimulation sim = new VehicleSimulation(config);
        VehicleState st = airborne(sim, 0, 0);
        st.engineRPM = 2000;
        BodyState body = new BodyState();
        body.linearVelocity.set(0, 0, 10);

        ControlInputs in = new ControlInputs();
        in.brake = 0.5;
        sim.step(st, in, body, NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        // off the throttle: the driven, braked rear left gets brake plus engine braking 2000 RPM * 0.2
        TestCars.close(0.5 * 4500, st.wheels[0].brakeTorque);
        TestCars.close(0.5 * 1500 + 400, st.wheels[2].brakeTorque);
        TestCars.close(400, st.wheels[3].brakeTorque);

        st = airborne(sim, 0, 0);
        st.engineRPM = 2000;
        in = new ControlInputs();
        in.throttle = 1;
        sim.step(st, in, body, NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(0, st.wheels[2].brakeTorque, 1e-12);
        // a wheel without brakes gets engine braking even on the throttle
        TestCars.close(400, st.wheels[3].brakeTorque);
        assertTrue(st.wheels[3].engineBraking);
    }

    @Test
    void handbrakeAndParkingReplaceTheBrake() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = airborne(sim, 0, 0);
        ControlInputs in = new ControlInputs();
        in.brake = 1;
        in.handbrake = 0.5;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(4500, st.wheels[0].brakeTorque, 1e-6);
        assertEquals(0.5 * 6000, st.wheels[2].brakeTorque, 1e-6);
        assertFalse(st.wheels[2].engineBraking);

        in = new ControlInputs();
        in.parking = true;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(6000, st.wheels[0].brakeTorque, 1e-6);
        assertEquals(6000, st.wheels[3].brakeTorque, 1e-6);
    }

    @Test
    void manualGearKeysShiftThroughNeutral() {
        VehicleConfig config = TestCars.sportsCar(SweepShape.RAYCAST);
        config.transmission.automaticGears = false;
        VehicleSimulation sim = new VehicleSimulation(config);
        VehicleState st = airborne(sim, 0, 0);
        ControlInputs in = new ControlInputs();
        in.gearUp = true;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        assertEquals(2, st.targetGear);
        assertEquals(0, st.currentGear);
        in.gearUp = false;
        for (int i = 0; i < 12; i++) {
            sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        }
        assertEquals(2, st.currentGear);
    }

    @Test
    void steeredWheelsTurnAndTheRestStayStraight() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = sim.newState();
        ControlInputs in = new ControlInputs();
        in.steering = 1;
        sim.step(st, in, new BodyState(), NOTHING, GRAVITY, DT, new TestCars.RecordingSink());
        // right turn at a standstill: the right front is the inner wheel and gets the full 40 degrees
        assertEquals(40, st.wheels[1].steeringAngle, 1e-6);
        assertTrue(st.wheels[0].steeringAngle > 0 && st.wheels[0].steeringAngle < 40);
        assertEquals(0, st.wheels[2].steeringAngle, 1e-12);
    }

    @Test
    void fallsAsleepAfterFifteenCalmUpdatesAndWakesOnAKey() {
        Inputs in = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        for (WheelState w : in.state.wheels) {
            w.inContact = true;
        }
        for (int i = 0; i < 15; i++) {
            in.update();
            assertFalse(in.state.sleeping, "update " + i);
        }
        in.update();
        assertTrue(in.state.sleeping);

        TestCars.RecordingSink sink = new TestCars.RecordingSink();
        in.sim.step(in.state, in.out, in.body, TestCars.floor(1), GRAVITY, DT, sink);
        assertTrue(sink.empty());

        in.raw.throttle = 1;
        in.update();
        assertFalse(in.state.sleeping);
        assertEquals(0, in.state.sleepCounter);
    }

    @Test
    void withoutReverseAsBrakeAStoppedCarSleepsOnItsBrakeAndWakesOnTheBrakeKey() {
        VehicleConfig config = TestCars.sportsCar(SweepShape.RAYCAST);
        config.input.reverseAsBrake = false;
        Inputs in = new Inputs(config);
        for (WheelState w : in.state.wheels) {
            w.inContact = true;
        }
        for (int i = 0; i < 16; i++) {
            in.update();
        }
        assertTrue(in.state.sleeping, "asleep on the brake it holds itself by");
        assertEquals(1, in.out.brake, 1e-12);

        in.raw.brake = 1;
        in.update();
        assertFalse(in.state.sleeping, "the brake key wakes it");
        in.raw.brake = 0;
        for (int i = 0; i < 16; i++) {
            in.update();
        }
        assertTrue(in.state.sleeping, "and let go of, it sleeps again");
    }

    @Test
    void neverSleepsOnASteepSlopeOrWithAWheelUp() {
        Inputs tilted = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        for (WheelState w : tilted.state.wheels) {
            w.inContact = true;
        }
        tilted.body.rotation.rotationX(Math.toRadians(35));
        Inputs lifted = new Inputs(TestCars.sportsCar(SweepShape.RAYCAST));
        for (int i = 1; i < 4; i++) {
            lifted.state.wheels[i].inContact = true;
        }
        for (int i = 0; i < 30; i++) {
            tilted.update();
            lifted.update();
        }
        assertFalse(tilted.state.sleeping);
        assertFalse(lifted.state.sleeping);
    }

    /** A sink that only records the hard-stop pushes it is asked for. */
    private static final class PushRecorder implements HardStopSink {
        final BodyState body = new BodyState();
        final List<double[]> pushes = new ArrayList<>();

        @Override
        public BodyState body() {
            return body;
        }

        @Override
        public void push(Vector3dc worldPoint, Vector3dc worldNormal, double depth) {
            pushes.add(new double[] {worldPoint.y(), worldNormal.y(), depth});
        }
    }

    @Test
    void hardStopPushesOnlyPastFullRaiseAndAtMostOneMetrePerSecond() {
        VehicleSimulation sim = new VehicleSimulation(unicycle());
        VehicleState st = sim.newState();
        WheelHit hit = st.wheels[0].hit;
        hit.blockingHit = true;
        hit.normal.set(0, 1, 0);
        PushRecorder sink = new PushRecorder();
        // rest centre at 0.3; a wheel centre 0.08 above it is within the 0.1 raise
        sink.body.position.set(0, 0.5, 0);
        hit.target.set(0, 0.38, 0);
        sim.solveHardStops(st, sink, DT);
        assertTrue(sink.pushes.isEmpty());

        // 0.4 above: 0.3 past full raise, pushed by 1/60 m this step
        hit.target.set(0, 0.7, 0);
        sim.solveHardStops(st, sink, DT);
        assertEquals(1, sink.pushes.size());
        assertEquals(0.3, sink.pushes.get(0)[0], 1e-7);
        assertEquals(1.0 / 60, sink.pushes.get(0)[2], 1e-12);

        // a small overlap is pushed out in full
        sink.pushes.clear();
        hit.target.set(0, 0.41, 0);
        sim.solveHardStops(st, sink, DT);
        assertEquals(0.01, sink.pushes.get(0)[2], 1e-7);
    }

    @Test
    void wheelStatusReportsTheProbeAndTyre() {
        VehicleSimulation sim = new VehicleSimulation(unicycle());
        VehicleState st = sim.newState();
        BodyState body = new BodyState();
        body.mass = 100;
        body.position.set(0, 0.47, 0);
        sim.step(st, new ControlInputs(), body, TestCars.floor(0.7), GRAVITY, DT, new TestCars.RecordingSink());
        WheelStatus status = sim.wheelStatus(st, 0, new WheelStatus());
        assertTrue(status.inContact);
        assertEquals(0, status.contactPoint.y, 1e-9);
        assertEquals(0.7, status.surfaceFriction, 1e-12);
        assertEquals(0.25, status.normalizedSuspensionLength, 1e-7);
        assertEquals(0.05, status.suspensionOffset, 1e-7);
        assertEquals(0.32f, status.wheelRadius, 1e-9);
        assertFalse(status.skidding);
    }

    @Test
    void stateCopiesCompareAndReset() {
        VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
        VehicleState st = sim.newState();
        st.engineOmega = 300;
        st.currentGear = 3;
        st.wheels[2].omega = 12;
        st.wheels[1].averaging[3] = 0.4;
        st.wheels[1].averagingNum = 4;
        st.wheels[0].hit.blockingHit = true;
        VehicleState copy = st.copy();
        assertTrue(copy.matches(st, 0));
        copy.wheels[1].averaging[3] = 0.5;
        assertFalse(copy.matches(st, 1e-2));
        copy.wheels[1].averaging[3] = 0.4;
        copy.wheels[2].omega += 1e-3;
        assertFalse(copy.matches(st, 1e-6));
        assertTrue(copy.matches(st, 1e-2));
        copy.currentGear = 2;
        assertFalse(copy.matches(st, 1));

        VehicleState other = new VehicleState(2);
        other.copyFrom(st);
        assertEquals(4, other.wheels.length);
        assertTrue(other.matches(st, 0));
        st.reset();
        assertTrue(st.matches(sim.newState(), 0));
    }
}
