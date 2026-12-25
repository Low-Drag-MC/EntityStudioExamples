package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.entitystudio.core.state.ESStateBytes;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A car cut down to what its saved state carries, with everything else nonsense, drives on exactly as the whole car
 * does: what the save leaves out, each step sets before anything reads it.
 */
class SavedCarStateTest {

    private static final int CUT_EVERY = 7;
    private static final int RUN = 25;

    /**
     * The cars cut: each probe shape, springs smoothed over samples, no engine model, one driven by gameplay's torque
     * alone, which builds on itself, gears changed by hand, the brake key only a brake.
     */
    enum Car {
        RAYCAST(SweepShape.RAYCAST, c -> {}),
        SPHERECAST(SweepShape.SPHERECAST, c -> {}),
        SMOOTHED_SPRINGS(SweepShape.RAYCAST, c -> c.wheels.forEach(w -> w.suspensionSmoothing = 4)),
        NO_ENGINE_MODEL(SweepShape.RAYCAST, c -> c.chassis.mechanicalSimEnabled = false),
        GAMEPLAY_TORQUE(SweepShape.RAYCAST, c -> {
            c.chassis.mechanicalSimEnabled = false;
            c.wheels.forEach(w -> w.externalTorqueCombineMethod = TorqueCombineMethod.ADDITIVE);
        }),
        HAND_GEARS(SweepShape.RAYCAST, c -> c.transmission.automaticGears = false),
        BRAKE_ONLY_BRAKES(SweepShape.RAYCAST, c -> c.input.reverseAsBrake = false);

        private final SweepShape shape;
        private final java.util.function.Consumer<VehicleConfig> tune;

        Car(SweepShape shape, java.util.function.Consumer<VehicleConfig> tune) {
            this.shape = shape;
            this.tune = tune;
        }

        VehicleConfig config() {
            VehicleConfig config = TestCars.sportsCar(shape);
            tune.accept(config);
            return config;
        }

        /**
         * Gameplay's torque on each wheel for the tick, for the car driven by it alone: as much again each tick on the
         * throttle, taken off three times as fast on the brake, so it adds up to none by the time the car coasts.
         */
        void push(TestCars.Driver driver, RawInputs raw) {
            if (this == GAMEPLAY_TORQUE) {
                for (WheelState w : driver.state.wheels) {
                    w.externalDriveTorque = 4 * raw.throttle - 12 * raw.brake;
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Car.class)
    void aCarCutToItsSavedStateDrivesOnExactlyAsTheWholeOne(Car car) {
        List<RawInputs> plan = plan(car == Car.HAND_GEARS);
        TestCars.Driver whole = driver(car);
        whole.body.state.position.set(0, 0.40 + 0.2 + 0.1 + 0.03, 0);
        List<VehicleState> states = new ArrayList<>();
        List<BodyState> bodies = new ArrayList<>();
        int startGear = whole.state.currentGear;
        int topGear = startGear;
        int lowGear = startGear;
        int samples = 0;
        double torque = 0;
        for (RawInputs raw : plan) {
            states.add(whole.state.copy());
            BodyState body = new BodyState();
            body.copyFrom(whole.body.state);
            bodies.add(body);
            whole.raw.copyFrom(raw);
            car.push(whole, raw);
            whole.tick();
            topGear = Math.max(topGear, whole.state.currentGear);
            lowGear = Math.min(lowGear, whole.state.currentGear);
            samples = Math.max(samples, whole.state.wheels[0].averagingNum);
            torque = Math.max(torque, whole.state.wheels[0].driveTorque);
        }
        assertTrue(
                car != Car.HAND_GEARS || startGear == 0 && topGear == 3,
                "into first on the throttle, then two up by hand: " + startGear + " to " + topGear);
        assertTrue(car != Car.SMOOTHED_SPRINGS || samples == 4, "the springs smoothed over four: " + samples);
        assertTrue(car != Car.GAMEPLAY_TORQUE || torque > 300, "gameplay's torque built up: " + torque);
        assertTrue(car != Car.BRAKE_ONLY_BRAKES || lowGear >= 0, "never backed up: " + lowGear);

        int cutAsleep = 0;
        int cutAwake = 0;
        for (int from = 0; from + RUN <= plan.size(); from += CUT_EVERY) {
            TestCars.Driver again = driver(car);
            again.state.copyFrom(states.get(from));
            again.body.state.copyFrom(bodies.get(from));
            TestCars.Driver cut = driver(car);
            cut.state.copyFrom(cut(states.get(from)));
            cut.body.state.copyFrom(bodies.get(from));
            assertTrue(Double.isNaN(cut.state.wheels[0].load) && Double.isNaN(cut.state.engineThrottle),
                    "the cut car starts from nonsense");
            if (states.get(from).sleeping) {
                cutAsleep++;
            } else {
                cutAwake++;
            }
            for (int t = from; t < from + RUN; t++) {
                again.raw.copyFrom(plan.get(t));
                cut.raw.copyFrom(plan.get(t));
                car.push(again, plan.get(t));
                car.push(cut, plan.get(t));
                again.tick();
                cut.tick();
                String at = "cut at tick " + from + ", after tick " + t;
                assertEquals(again.body.state.position, cut.body.state.position, at);
                assertEquals(again.body.state.rotation, cut.body.state.rotation, at);
                assertEquals(again.body.state.linearVelocity, cut.body.state.linearVelocity, at);
                assertEquals(again.body.state.angularVelocity, cut.body.state.angularVelocity, at);
                assertTrue(cut.state.matches(again.state, 0), at);
                if (!again.state.sleeping) {
                    assertMadeAgain(again.state, cut.state, car.config().chassis.mechanicalSimEnabled, at);
                }
            }
        }
        assertTrue(cutAsleep > 3 && cutAwake > 20, cutAsleep + " asleep, " + cutAwake + " awake");
    }

    /**
     * Settles and sleeps, drives, steers, brakes, slides on the handbrake, then coasts to a stop and sleeps again; by
     * hand, a gear up as it drives off (the throttle puts it in first), another as it steers, and one back down as it
     * brakes.
     */
    private static List<RawInputs> plan(boolean byHand) {
        List<RawInputs> plan = new ArrayList<>();
        add(plan, 80, r -> {});
        add(plan, 1, r -> {
            r.throttle = 1;
            r.gearUp = byHand;
        });
        add(plan, 59, r -> r.throttle = 1);
        add(plan, 1, r -> {
            r.throttle = 1;
            r.steering = 1;
            r.gearUp = byHand;
        });
        add(plan, 29, r -> {
            r.throttle = 1;
            r.steering = 1;
            r.nitro = true;
        });
        add(plan, 1, r -> {
            r.brake = 1;
            r.gearDown = byHand;
        });
        add(plan, 29, r -> r.brake = 1);
        add(plan, 20, r -> {
            r.handbrake = true;
            r.steering = -1;
        });
        add(plan, 120, r -> {});
        return plan;
    }

    private static void add(List<RawInputs> plan, int ticks, java.util.function.Consumer<RawInputs> held) {
        for (int i = 0; i < ticks; i++) {
            RawInputs raw = new RawInputs();
            held.accept(raw);
            plan.add(raw);
        }
    }

    private static TestCars.Driver driver(Car car) {
        return new TestCars.Driver(car.config(), TestCars.floor(TestCars.GROUND_FRICTION));
    }

    /**
     * {@code full} through the car's saved state into a state whose every other number is nonsense. What only the
     * watched part carries, saved too but to a float, is made nonsense after: a step sets it before reading it.
     */
    private static VehicleState cut(VehicleState full) {
        VehicleMoveBlock from = new VehicleMoveBlock();
        from.sim = full.copy();
        ESStateBytes out = new ESStateBytes(256);
        VehicleMoveBlock.SCHEMA.write(from, VehicleMoveBlock.SCHEMA.allMask(), out);
        VehicleMoveBlock into = new VehicleMoveBlock();
        into.sim = nonsense(full);
        VehicleMoveBlock.SCHEMA.read(into, VehicleMoveBlock.SCHEMA.allMask(), ESStateBytes.reading(out.toByteArray()));
        VehicleState s = into.sim;
        s.inAir = !full.inAir;
        s.forwardSpeed = Double.NaN;
        for (WheelState w : s.wheels) {
            w.steeringAngle = w.suspensionOffset = w.groundSpeedLat = w.slipAngle = Double.NaN;
        }
        return s;
    }

    /** {@code full}'s shape with not a number everywhere, each flag the other way and every count wrong. */
    private static VehicleState nonsense(VehicleState full) {
        double x = Double.NaN;
        VehicleState s = new VehicleState(full.wheels.length);
        s.nitroCharge = s.nitroBoost = x;
        s.nitroSpent = !full.nitroSpent;
        s.engineOmega = s.engineRPM = s.engineThrottle = s.engineTargetSpeed = x;
        s.engineFreeRunning = !full.engineFreeRunning;
        s.currentGear = s.targetGear = s.requestedGear = 37;
        s.gearChangeTime = s.transmissionEngineRPM = x;
        s.allowedToChangeGear = !full.allowedToChangeGear;
        s.throttleInput = s.brakeInput = s.steeringInput = s.handbrakeInput = x;
        s.pitchInput = s.rollInput = s.yawInput = s.prevSteeringInput = x;
        s.sleeping = !full.sleeping;
        s.sleepCounter = 37;
        s.inAir = !full.inAir;
        s.wheelsOnGround = 37;
        s.allWheelsOnGround = !full.allWheelsOnGround;
        s.forwardSpeed = x;
        for (int i = 0; i < s.wheels.length; i++) {
            WheelState w = s.wheels[i];
            WheelState f = full.wheels[i];
            w.omega = w.angularPosition = w.steeringAngle = w.driveTorque = w.brakeTorque = x;
            w.engineBraking = !f.engineBraking;
            w.externalDriveTorque = w.externalBrakeTorque = w.load = w.surfaceFriction = w.massPerWheel = x;
            w.groundSpeedLong = w.groundSpeedLat = w.slipAngle = w.availableGrip = w.forceLong = w.forceLat = x;
            w.inContact = !f.inContact;
            w.absActivated = !f.absActivated;
            w.clipping = !f.clipping;
            w.displacementInput = w.springDisplacement = w.lastDisplacement = w.suspensionForce = x;
            java.util.Arrays.fill(w.averaging, x);
            w.averagingCount = w.averagingNum = 7;
            w.suspensionOffset = x;
            w.hit.blockingHit = !f.hit.blockingHit;
            w.hit.impactPoint.set(x);
            w.hit.normal.set(x);
            w.hit.location.set(x);
            w.hit.target.set(x);
            w.hit.distance = w.hit.friction = x;
            w.worldVelocity.set(x);
        }
        return s;
    }

    /**
     * What an awake step sets before reading it, set again on the cut car. Without the engine model nothing steps the
     * engine and the gearbox, which neither set nor read theirs.
     */
    private static void assertMadeAgain(VehicleState again, VehicleState cut, boolean engineModel, String at) {
        assertEquals(again.forwardSpeed, cut.forwardSpeed, at);
        assertEquals(again.inAir, cut.inAir, at);
        assertEquals(again.wheelsOnGround, cut.wheelsOnGround, at);
        if (engineModel) {
            assertEquals(again.engineThrottle, cut.engineThrottle, at);
            assertEquals(again.transmissionEngineRPM, cut.transmissionEngineRPM, at);
        }
        for (int i = 0; i < again.wheels.length; i++) {
            WheelState a = again.wheels[i];
            WheelState c = cut.wheels[i];
            assertEquals(a.steeringAngle, c.steeringAngle, at);
            assertEquals(a.brakeTorque, c.brakeTorque, at);
            assertEquals(a.load, c.load, at);
            assertEquals(a.slipAngle, c.slipAngle, at);
            assertEquals(a.forceLong, c.forceLong, at);
            assertEquals(a.forceLat, c.forceLat, at);
            assertEquals(a.suspensionOffset, c.suspensionOffset, at);
            assertEquals(a.hit.impactPoint, c.hit.impactPoint, at);
        }
    }
}
