package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The sports car driven end to end on a rigid body, as the game will drive it. */
class SportsCarTest {

    /**
     * Each wheel carries a quarter of 1500 kg. A spring of 25000 N/m holds 3678.75 N at 0.14715 m of compression, and
     * compression counts from full drop, 0.1 below rest: the wheel sits 0.04715 above its rest position. The rear rest
     * centres are 0.2 below the origin and the tyre's centre is 0.40 above the floor.
     */
    private static final double RIDE_HEIGHT = 0.40 + 0.2 - (1500 * TestCars.G / 4 / 25000 - 0.1);

    private static TestCars.Driver dropped(SweepShape shape) {
        TestCars.Driver d = new TestCars.Driver(TestCars.sportsCar(shape), TestCars.floor(TestCars.GROUND_FRICTION));
        // wheels hanging at full drop, 3 cm above the floor
        d.body.state.position.set(0, 0.40 + 0.2 + 0.1 + 0.03, 0);
        return d;
    }

    private static double pitchDegrees(TestCars.Driver d) {
        Vector3d forward = d.body.state.forward(new Vector3d());
        return Math.toDegrees(Math.asin(forward.y));
    }

    private static double rollDegrees(TestCars.Driver d) {
        Vector3d right = d.body.state.right(new Vector3d());
        return Math.toDegrees(Math.asin(right.y));
    }

    @ParameterizedTest
    @EnumSource(SweepShape.class)
    void settlesAtRideHeight(SweepShape shape) {
        TestCars.Driver d = dropped(shape);
        // no sleeping, so the height is read once the springs have fully settled
        d.sim.config().chassis.sleepThreshold = 0;
        d.run(4);
        assertTrue(d.allWheelsHit());
        assertEquals(RIDE_HEIGHT, d.body.state.position.y, 0.003);
        assertEquals(0, pitchDegrees(d), 0.2);
        assertEquals(0, rollDegrees(d), 0.05);
        assertTrue(d.body.state.linearVelocity.length() < 0.01, d.body.state.linearVelocity.toString());
        assertTrue(Math.abs(d.body.state.position.z) < 0.01);
        for (WheelState w : d.state.wheels) {
            assertEquals(1500 * TestCars.G / 4, w.load, 30);
        }
        assertEquals(0, d.state.currentGear);
    }

    @Test
    void fallsAsleepOnceSettledAndWakesOnThrottle() {
        TestCars.Driver d = dropped(SweepShape.SPHERECAST);
        d.run(4);
        assertTrue(d.state.sleeping);
        assertEquals(RIDE_HEIGHT, d.body.state.position.y, 0.02);
        d.raw.throttle = 1;
        d.tick();
        assertFalse(d.state.sleeping);
        d.run(1);
        assertTrue(d.forwardSpeed() > 2, "speed " + d.forwardSpeed());
    }

    @ParameterizedTest
    @EnumSource(SweepShape.class)
    void fullThrottleAcceleratesAndShiftsUp(SweepShape shape) {
        TestCars.Driver d = dropped(shape);
        d.run(3);
        boolean[] lostContact = {false};
        double[] worstPitch = {0};
        d.afterStep = () -> {
            lostContact[0] |= !d.allWheelsHit();
            worstPitch[0] = Math.max(worstPitch[0], Math.abs(pitchDegrees(d)));
        };
        d.raw.throttle = 1;
        double previous = 0;
        int highestGear = 0;
        for (int second = 1; second <= 8; second++) {
            for (int i = 0; i < 20; i++) {
                d.tick();
                highestGear = Math.max(highestGear, d.state.currentGear);
            }
            double speed = d.forwardSpeed();
            assertTrue(speed > previous, "second " + second + ": " + speed + " after " + previous);
            previous = speed;
        }
        assertTrue(previous > 25, "top speed after 8 s: " + previous);
        assertTrue(highestGear >= 2, "gear " + highestGear);
        assertFalse(lostContact[0]);
        assertTrue(worstPitch[0] < 3, "pitch " + worstPitch[0]);
        Vector3dc p = d.body.state.position;
        assertTrue(Math.abs(p.x()) < 0.5, "drifted sideways " + p.x());
        assertTrue(d.state.engineRPM <= 7000 + 1e-6);
    }

    @Test
    void brakingStopsTheCarAndThenReverses() {
        TestCars.Driver d = dropped(SweepShape.SPHERECAST);
        d.run(2);
        d.raw.throttle = 1;
        d.run(3);
        assertTrue(d.forwardSpeed() > 10);
        d.raw.throttle = 0;
        d.raw.brake = 1;
        double speed = d.forwardSpeed();
        for (int i = 0; i < 200 && d.forwardSpeed() > 0.5; i++) {
            d.tick();
            assertTrue(d.forwardSpeed() < speed + 1e-6);
            speed = d.forwardSpeed();
        }
        assertTrue(d.forwardSpeed() < 0.5);
        d.run(3);
        assertEquals(-1, d.state.currentGear);
        assertTrue(d.forwardSpeed() < -1, "reversing at " + d.forwardSpeed());
    }

    @Test
    void steeringTurnsTheCarRight() {
        TestCars.Driver d = dropped(SweepShape.SPHERECAST);
        d.run(2);
        d.raw.throttle = 0.6;
        d.run(2);
        d.raw.steering = 0.6;
        d.run(1);
        // heading turned toward -x, the car's right
        Vector3d forward = d.body.state.forward(new Vector3d());
        assertTrue(forward.x < -0.1, "forward " + forward);
        assertTrue(d.body.state.position.x < 0);
        assertTrue(d.allWheelsHit());
    }

    /**
     * The front wheels are put over a half slab and the hard stop alone lifts the car: no forces, no gravity, the body
     * moved only by the hard-stop pushes. Each wheel's push is at most 1/60 m a step; the two front pushes also lift
     * each other's side a little, so the front axle rises by less than 2/60 m a step.
     */
    @Test
    void halfSlabIsClimbedGraduallyByTheHardStop() {
        VehicleConfig config = TestCars.sportsCar(SweepShape.SPHERECAST);
        BlockBoxes world = TestCars.floorWith(1, new double[] {-5, 0, 0.6, 5, 0.5, 5});
        VehicleSimulation sim = TestCars.weighedAsABox(new VehicleSimulation(config));
        VehicleState st = sim.newState();
        RigidBody body = new RigidBody(sim.massProperties());
        body.state.position.set(0, RIDE_HEIGHT, 0);
        ForceSink ignore = new ForceSink() {
            @Override
            public void addForceAtPoint(Vector3dc force, Vector3dc worldPoint) {}

            @Override
            public void addForce(Vector3dc force) {}

            @Override
            public void addTorque(Vector3dc torque) {}
        };
        double[] deepest = {0};
        HardStopSink recorder = new HardStopSink() {
            @Override
            public BodyState body() {
                return body.state;
            }

            @Override
            public void push(Vector3dc worldPoint, Vector3dc worldNormal, double depth) {
                deepest[0] = Math.max(deepest[0], depth);
                body.push(worldPoint, worldNormal, depth);
            }
        };
        Vector3d frontAxle = new Vector3d(0, -0.21, 1.35);
        double previous = body.state.toWorldPoint(frontAxle, new Vector3d()).y;
        int steps = 0;
        for (int i = 0; i < 120; i++) {
            sim.step(st, new ControlInputs(), body.state, world, new Vector3d(), VehicleSimulation.STEP, ignore);
            sim.solveHardStops(st, recorder, VehicleSimulation.STEP);
            double height = body.state.toWorldPoint(frontAxle, new Vector3d()).y;
            assertTrue(height - previous < 2.0 / 60, "step " + i + " rose " + (height - previous));
            if (height - previous > 1e-6) {
                steps++;
            }
            previous = height;
        }
        assertEquals(1.0 / 60, deepest[0], 1e-12);
        // the front wheels are on the slab and the springs fully raised; it took many small steps to get there
        assertEquals(0.5, st.wheels[0].hit.impactPoint.y, 1e-6);
        assertEquals(0.5, st.wheels[1].hit.impactPoint.y, 1e-6);
        assertEquals(0.1, SuspensionSim.suspensionOffset(config.wheels.get(0), st.wheels[0]), 0.02);
        assertTrue(steps >= 15, "rose over " + steps + " steps");
        assertEquals(0, st.wheels[2].hit.impactPoint.y, 1e-6);
    }

    /**
     * Driven at a half slab in the world's gravity, about three times a real car's, on springs stiff enough for it, at
     * part throttle and from several run-ups: the car gets onto the slab with all four wheels, drives on level and keeps
     * going. Its nose rises no further than the climb itself asks; the slab's edge does not throw it up. With the edge's
     * own slanted normal (see {@code WheelProbe}) these cars pitched up 33 to 72 degrees and a third of them stalled.
     */
    @ParameterizedTest
    @ValueSource(doubles = {4.4, 4.5, 5, 12})
    void drivesUpAHalfSlabInTheWorldsGravity(double runUp) {
        VehicleConfig config = TestCars.sportsCar(SweepShape.SPHERECAST);
        for (WheelSetup w : config.wheels) {
            // a quarter of the car's weight holds each spring at its resting length
            w.springRate = 120000f;
        }
        TestCars.Driver d = new TestCars.Driver(config,
                TestCars.floorWith(TestCars.GROUND_FRICTION, new double[] {-5, 0, runUp, 5, 0.5, 80}));
        d.gravity.set(0, -32, 0);
        d.body.state.position.set(0, 0.62, 0);
        d.run(1);
        d.raw.throttle = 0.7;
        boolean onTop = false;
        double steepest = 0;
        for (int t = 0; t < 100 && !onTop; t++) {
            d.tick();
            steepest = Math.max(steepest, Math.abs(pitchDegrees(d)));
            onTop = Math.abs(pitchDegrees(d)) < 2;
            for (WheelState w : d.state.wheels) {
                onTop &= w.hit.blockingHit && Math.abs(w.hit.impactPoint.y - 0.5) < 1e-6;
            }
        }
        assertTrue(onTop, "at " + d.body.state.position + ", pitched " + pitchDegrees(d));
        assertEquals(0.6 + 0.5, d.body.state.position.y, 0.05);
        assertTrue(steepest < 30, "pitched up to " + steepest);
        assertTrue(d.forwardSpeed() > 2, "speed after the climb " + d.forwardSpeed());
    }

    @Test
    void aFullBlockIsNotClimbed() {
        TestCars.Driver d = new TestCars.Driver(TestCars.sportsCar(SweepShape.SPHERECAST),
                TestCars.floorWith(TestCars.GROUND_FRICTION, new double[] {-5, 0, 1.4, 5, 1, 5}));
        d.body.state.position.set(0, RIDE_HEIGHT, 0);
        d.run(3);
        // the block starts just behind the front wheel centres: their probes start inside it and ignore it
        assertEquals(0, d.state.wheels[0].hit.impactPoint.y, 1e-6);
        assertEquals(RIDE_HEIGHT, d.body.state.position.y, 0.02);
    }
}
