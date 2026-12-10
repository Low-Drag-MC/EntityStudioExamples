package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Springs, dampers, the mass each spring carries, and the smoothing of the drawn wheel. */
class SuspensionTest {

    private static final double DT = 1.0 / 60.0;
    /** Lengths here are a few tenths of a metre built from float settings: good to a few 1e-9. */
    private static final double EPS = 1e-7;

    /** Raise 0.1, drop 0.1, radius 0.32, 25000 N/m. */
    private final WheelSetup setup = new WheelSetup();
    private final WheelState wheel = new WheelState();

    @Test
    void probeLengthSetsTheSpringsCompression() {
        // probe length 0.37 from 0.1 above rest: the tyre bottom is 0.05 above where it rests
        SuspensionSim.setSuspensionLength(setup, wheel, 0.37, 0.32);
        assertEquals(0.05, wheel.displacementInput, EPS);
        assertEquals(0.15, wheel.springDisplacement, EPS);
        assertEquals(0.25, SuspensionSim.normalizedLength(setup, wheel), EPS);
        assertEquals(0.05, SuspensionSim.suspensionOffset(setup, wheel), EPS);
    }

    @Test
    void springAndDamperForce() {
        SuspensionSim.setSuspensionLength(setup, wheel, 0.37, 0.32);
        // first contact: the damper sees the spring compress from 0 to 0.15 in one step
        TestCars.close(0.15 * 25000 + 0.15 * 60 * 1000, SuspensionSim.simulate(setup, wheel, 1000, DT));
        TestCars.close(0.15 * 25000, SuspensionSim.simulate(setup, wheel, 1000, DT));
        // extending 1 cm in a step pulls back
        SuspensionSim.setSuspensionLength(setup, wheel, 0.38, 0.32);
        TestCars.close(0.14 * 25000 - 0.01 * 60 * 1000, SuspensionSim.simulate(setup, wheel, 1000, DT));
    }

    @Test
    void missingTheGroundLeavesTheWheelFullyDropped() {
        SuspensionSim.setSuspensionLength(setup, wheel, SuspensionSim.traceLength(setup), 0.32);
        assertEquals(0, wheel.springDisplacement, EPS);
        assertEquals(1, SuspensionSim.normalizedLength(setup, wheel), EPS);
        assertEquals(-0.1, SuspensionSim.suspensionOffset(setup, wheel), EPS);
    }

    @Test
    void dampingIsTheRatioOfCritical() {
        // critical damping 2 * sqrt(k m) = 2 * sqrt(25000 * 375)
        assertEquals(0.5 * 2 * Math.sqrt(25000.0 * 375), SuspensionSim.damping(25000, 375, 0.5), 1e-9);
        assertEquals(2 * Math.sqrt(25000.0 * 375), SuspensionSim.damping(25000, 375, 3), 1e-9);
        assertEquals(0, SuspensionSim.damping(25000, 0, 0.5), EPS);
    }

    @Test
    void smoothingAveragesTheLastSamples() {
        setup.suspensionSmoothing = 3;
        double[] displacements = {0.2, 0.1, 0.0, 0.05};
        double[] expected = {0, -0.05, -0.1, -0.15};
        for (int i = 0; i < displacements.length; i++) {
            wheel.springDisplacement = displacements[i];
            assertEquals(expected[i], SuspensionSim.springLength(setup, wheel), EPS);
        }
    }

    @Test
    void drawnWheelEasesTowardTheSimulatedOffset() {
        setup.suspensionSmoothing = 5;
        SuspensionOffsetSmoother smoother = new SuspensionOffsetSmoother();
        WheelStatus status = new WheelStatus();
        status.inContact = true;
        status.suspensionOffset = 0.04;
        assertEquals(0.04, smoother.update(0, setup, status), EPS);
        status.suspensionOffset = 0.08;
        assertEquals(0.04 + 0.04 * 6 / 11, smoother.update(0, setup, status), EPS);
        status.suspensionOffset = 0.5;
        assertEquals(0.1, smoother.update(0, setup, status), EPS);
        status.inContact = false;
        assertEquals(-0.1, smoother.update(0, setup, status), EPS);
        smoother.reset();
        status.inContact = true;
        status.suspensionOffset = 0.02;
        assertEquals(0.02, smoother.update(0, setup, status), EPS);
    }

    @Test
    void sprungMassesForASymmetricCar() {
        double[][] wheels = {{1.3, 0.8}, {1.3, -0.8}, {-1.3, 0.8}, {-1.3, -0.8}};
        assertArrayEquals(new double[] {375, 375, 375, 375}, SprungMasses.compute(wheels, 1500), 1e-9);
    }

    @Test
    void sprungMassesFollowTheBalancePoint() {
        // balance point 1.0 behind the front axle and 1.5 ahead of the rear: the front carries 1.5 / 2.5
        double[][] wheels = {{1.0, 0.8}, {1.0, -0.8}, {-1.5, 0.8}, {-1.5, -0.8}};
        assertArrayEquals(new double[] {450, 450, 300, 300}, SprungMasses.compute(wheels, 1500), 1e-9);
    }

    @Test
    void threeSpringsHaveOneBalancedSplit() {
        double[][] wheels = {{0, 1}, {-1, -1}, {1, -1}};
        assertArrayEquals(new double[] {50, 25, 25}, SprungMasses.compute(wheels, 100), 1e-9);
    }

    @Test
    void twoSpringsShareByTheLever() {
        // 1 m from the first spring and 3 m from the second: the nearer one carries three quarters
        double[] masses = SprungMasses.compute(new double[][] {{1, 0}, {-3, 0}}, 100);
        assertArrayEquals(new double[] {75, 25}, masses, 1e-9);
    }

    @Test
    void anUnevenLayoutStillBalances() {
        double[][] wheels = {{1.2, 0.7}, {1.0, -0.8}, {-1.4, 0.9}, {-1.5, -0.75}};
        double[] masses = new double[4];
        assertTrue(SprungMasses.solve(wheels, 1000, masses));
        double total = 0;
        double momentA = 0;
        double momentB = 0;
        for (int i = 0; i < 4; i++) {
            assertTrue(masses[i] > 0);
            total += masses[i];
            momentA += masses[i] * wheels[i][0];
            momentB += masses[i] * wheels[i][1];
        }
        assertEquals(1000, total, 1e-9);
        assertEquals(0, momentA, 1e-9);
        assertEquals(0, momentB, 1e-9);
    }

    @Test
    void anImpossibleLayoutSharesEqually() {
        double[][] wheels = {{1, 1}, {2, 1}, {3, 1}};
        double[] masses = new double[3];
        assertFalse(SprungMasses.solve(wheels, 90, masses));
        assertArrayEquals(new double[] {30, 30, 30}, SprungMasses.compute(wheels, 90), 1e-9);
    }
}
