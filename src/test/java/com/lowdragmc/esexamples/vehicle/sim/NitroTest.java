package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.entitystudio.core.state.ESStateBytes;
import com.lowdragmc.esexamples.vehicle.VehicleMoveBlock;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

/** The nitro: when it burns, what it costs, what it gives, and that it is saved, sent and rolled back with the car. */
class NitroTest {

    private static final double TICK = 0.05;

    final VehicleSimulation sim = new VehicleSimulation(TestCars.sportsCar(SweepShape.RAYCAST));
    final VehicleNitroSettings nitro = sim.config().nitro;
    final VehicleState st = sim.newState();
    final BodyState body = new BodyState();
    final RawInputs raw = new RawInputs();
    final ControlInputs controls = new ControlInputs();

    NitroTest() {
        body.linearVelocity.z = 12;
        raw.nitro = true;
        raw.throttle = 1;
        st.currentGear = st.targetGear = 1;
        grounded(4);
    }

    private void grounded(int wheels) {
        for (int i = 0; i < st.wheels.length; i++) {
            st.wheels[i].inContact = i < wheels;
        }
    }

    private void step(int ticks) {
        for (int i = 0; i < ticks; i++) {
            sim.updateInputs(st, raw, body, new Vector3d(0, -9.81, 0), TICK, controls);
        }
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds / TICK);
    }

    @Test
    void runsDryAndStaysOutUntilLetGoAndPartlyFull() {
        step(ticks(nitro.burnSeconds) - 1);
        assertEquals(1, st.nitroBoost);
        assertFalse(st.nitroSpent);
        step(1);
        assertEquals(0, st.nitroCharge);
        assertTrue(st.nitroSpent);
        // held on, it fills and does not light
        step(ticks(nitro.refillSeconds * nitro.restartCharge) + 2);
        assertEquals(0, st.nitroBoost);
        assertTrue(st.nitroSpent);
        raw.nitro = false;
        step(1);
        assertFalse(st.nitroSpent);
        raw.nitro = true;
        step(4);
        assertEquals(1, st.nitroBoost);
    }

    @Test
    void letGoTooSoonItIsStillSpent() {
        step(ticks(nitro.burnSeconds));
        raw.nitro = false;
        step(ticks(nitro.refillSeconds * nitro.restartCharge) - 2);
        assertTrue(st.nitroSpent);
        step(4);
        assertFalse(st.nitroSpent);
    }

    @Test
    void theBrakesAndReversingPutItOut() {
        step(4);
        assertEquals(1, st.nitroBoost);
        raw.brake = 1;
        step(1);
        assertEquals(0, st.nitroBoost);
        raw.brake = 0;
        body.linearVelocity.z = -9;
        step(8);
        assertEquals(0, st.nitroBoost);
        body.linearVelocity.z = 12;
        raw.handbrake = true;
        step(8);
        assertEquals(0, st.nitroBoost);
        raw.handbrake = false;
        raw.parked = true;
        step(8);
        assertEquals(0, st.nitroBoost);
    }

    @Test
    void costsNothingWhereItDoesNotBurn() {
        raw.throttle = nitro.minThrottle - 0.05;
        step(5);
        assertEquals(1, st.nitroCharge);
        raw.throttle = 1;
        grounded(1);
        step(5);
        assertEquals(1, st.nitroCharge, "in the air");
        body.linearVelocity.z = 0;
        grounded(4);
        step(5);
        assertEquals(1, st.nitroCharge, "standing still");
        assertEquals(0, st.nitroBoost);
        nitro.enabled = false;
        body.linearVelocity.z = 12;
        step(5);
        assertEquals(1, st.nitroCharge, "switched off");
        assertEquals(0, st.nitroBoost);
    }

    @Test
    void burnsOnThroughAGearChange() {
        step(4);
        st.currentGear = 0;
        st.targetGear = 2;
        double before = st.nitroCharge;
        step(4);
        assertEquals(1, st.nitroBoost);
        assertTrue(st.nitroCharge < before);
    }

    @Test
    void pushesACarOnTheRoad() {
        TestCars.Driver plain = driver();
        TestCars.Driver boosted = driver();
        for (int i = 0; i < 60; i++) {
            plain.raw.throttle = 1;
            boosted.raw.throttle = 1;
            boosted.raw.nitro = i >= 15;
            plain.tick();
            boosted.tick();
        }
        assertTrue(
                boosted.state.forwardSpeed > plain.state.forwardSpeed + 8,
                boosted.state.forwardSpeed + " with it, " + plain.state.forwardSpeed + " without");
    }

    private static TestCars.Driver driver() {
        TestCars.Driver driver = new TestCars.Driver(
                TestCars.sportsCar(SweepShape.RAYCAST), TestCars.floor(TestCars.GROUND_FRICTION));
        driver.body.state.position.set(0, 0.73, 0);
        return driver;
    }

    @Test
    void doesNotPushInTheAirNorPastItsTopSpeed() {
        st.nitroBoost = 1;
        st.forwardSpeed = 20;
        st.wheelsOnGround = 4;
        assertEquals(nitro.acceleration * 1500, NitroSim.thrust(nitro, st, 1500), 1e-6);
        st.forwardSpeed = nitro.topSpeed - NitroSim.FADE_SPEED / 2;
        assertEquals(nitro.acceleration * 750, NitroSim.thrust(nitro, st, 1500), 1);
        st.forwardSpeed = nitro.topSpeed + 5;
        assertEquals(0, NitroSim.thrust(nitro, st, 1500));

        BodyState flying = new BodyState();
        flying.position.set(0, 50, 0);
        flying.linearVelocity.set(0, 0, 20);
        Vector3d pushed = new Vector3d();
        sim.step(st, controls, flying, TestCars.floor(TestCars.GROUND_FRICTION), new Vector3d(0, -32, 0), TICK,
                new ForceSink() {
                    @Override
                    public void addForceAtPoint(Vector3dc force, Vector3dc point) {
                        pushed.add(force);
                    }

                    @Override
                    public void addForce(Vector3dc force) {
                        pushed.add(force);
                    }

                    @Override
                    public void addTorque(Vector3dc torque) {}
                });
        assertTrue(pushed.z <= 0, "pushed on in the air: " + pushed.z);
    }

    @Test
    void isCopiedComparedAndReset() {
        step(18);
        VehicleState copy = st.copy();
        step(8);
        assertFalse(copy.matches(st, 0));
        st.copyFrom(copy);
        assertTrue(copy.matches(st, 0));
        assertEquals(1 - 18 * TICK / nitro.burnSeconds, st.nitroCharge, 1e-9);
        st.reset();
        assertEquals(1, st.nitroCharge);
        assertEquals(0, st.nitroBoost);
        assertFalse(st.nitroSpent);
    }

    // ---- saved and sent

    @Test
    void isSavedInFullAndACarSavedWithoutItIsFull() {
        step(12);
        VehicleMoveBlock saved = block(st);
        VehicleMoveBlock loaded = block(null);
        loaded.sim.nitroSpent = true;
        read(loaded, VehicleMoveBlock.SCHEMA.allMask(), write(saved, VehicleMoveBlock.SCHEMA.allMask()));
        assertEquals(st.nitroCharge, loaded.sim.nitroCharge);
        assertEquals(st.nitroBoost, loaded.sim.nitroBoost);
        assertFalse(loaded.sim.nitroSpent);

        long before = VehicleMoveBlock.SCHEMA.allMask() & ~field("nitro") & ~field("nitroWatched");
        VehicleMoveBlock old = block(null);
        read(old, before, write(saved, before));
        assertEquals(1, old.sim.nitroCharge);
        assertEquals(0, old.sim.nitroBoost);
        assertFalse(old.sim.nitroSpent);
    }

    @Test
    void nonsenseInASaveIsPutRight() {
        VehicleMoveBlock broken = block(st);
        broken.sim.nitroCharge = Double.NaN;
        broken.sim.nitroBoost = Double.POSITIVE_INFINITY;
        VehicleMoveBlock loaded = block(null);
        read(loaded, field("nitro"), write(broken, field("nitro")));
        assertEquals(1, loaded.sim.nitroCharge);
        assertEquals(0, loaded.sim.nitroBoost);
    }

    @Test
    void aWatcherSeesItToAHundredth() {
        long watched = field("nitroWatched");
        for (int left = 0; left <= 100; left += 5) {
            for (boolean spent : new boolean[] {false, true}) {
                VehicleMoveBlock sent = block(st);
                sent.sim.nitroCharge = left / 100.0;
                sent.sim.nitroBoost = 1 - left / 100.0;
                sent.sim.nitroSpent = spent;
                VehicleMoveBlock seen = block(null);
                read(seen, watched, write(sent, watched));
                assertEquals(sent.sim.nitroCharge, seen.sim.nitroCharge, 0.0101);
                assertEquals(sent.sim.nitroBoost, seen.sim.nitroBoost, 0.0101);
                assertEquals(spent, seen.sim.nitroSpent);
            }
        }
    }

    private VehicleMoveBlock block(VehicleState state) {
        VehicleMoveBlock block = new VehicleMoveBlock();
        block.fit(sim.config().wheels.size());
        if (state != null) {
            block.sim.copyFrom(state);
        }
        return block;
    }

    private static byte[] write(VehicleMoveBlock block, long mask) {
        ESStateBytes bytes = new ESStateBytes(256);
        VehicleMoveBlock.SCHEMA.write(block, mask, bytes);
        return bytes.toByteArray();
    }

    private static void read(VehicleMoveBlock block, long mask, byte[] bytes) {
        VehicleMoveBlock.SCHEMA.read(block, mask, ESStateBytes.reading(bytes));
    }

    private static long field(String name) {
        long bit = 0;
        for (int i = 0; i < VehicleMoveBlock.SCHEMA.size(); i++) {
            if (name.equals(VehicleMoveBlock.SCHEMA.field(i).name())) {
                bit = 1L << i;
            }
        }
        assertNotEquals(0, bit, name);
        return bit;
    }
}
