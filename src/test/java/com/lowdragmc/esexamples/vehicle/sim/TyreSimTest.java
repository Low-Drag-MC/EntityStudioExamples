package com.lowdragmc.esexamples.vehicle.sim;

import static com.lowdragmc.esexamples.vehicle.sim.TestCars.close;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * One tyre, one step. Every case is a 0.32 m, 20 kg wheel (inertia 1.024 kg m^2) carrying 4000 N on friction 1 with
 * grip multiplier 2, so 8000 N of grip, rolling forward at 10 m/s, a 250 kg share of the car, at 60 steps a second.
 */
class TyreSimTest {

    private static final double DT = 1.0 / 60.0;

    private final WheelSetup setup = new WheelSetup();
    private final WheelState wheel = new WheelState();

    private void rolling(double forward, double sideways) {
        wheel.load = 4000;
        wheel.inContact = true;
        wheel.surfaceFriction = 1;
        wheel.massPerWheel = 250;
        wheel.groundSpeedLong = forward;
        wheel.groundSpeedLat = sideways;
        wheel.omega = forward / 0.32;
    }

    @Test
    void driveWithinGripPushesAndRolls() {
        rolling(10, 0);
        wheel.driveTorque = 1000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(1000 / 0.32, wheel.forceLong);
        assertEquals(0, wheel.forceLat, 1e-12);
        close(8000, wheel.availableGrip);
        close(10 / 0.32, wheel.omega);
        assertFalse(wheel.clipping);
    }

    @Test
    void driveOverGripSpinsTheWheelAndIsClippedToGrip() {
        rolling(10, 0);
        wheel.driveTorque = 4000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        // 12500 N asked, 8000 N of grip: 4500 N * 0.32 m = 1440 N m spare spins the wheel up
        close(10 / 0.32 + 1440 / 1.024 / 60, wheel.omega);
        close(8000, wheel.forceLong);
        assertTrue(wheel.clipping);
        assertTrue(TyreSim.slipping(setup, wheel));
    }

    @Test
    void tractionControlHoldsDriveJustUnderGrip() {
        setup.tractionControlEnabled = true;
        rolling(10, 0);
        wheel.driveTorque = 4000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(8000 * 0.98, wheel.forceLong);
        assertFalse(wheel.clipping);
        // the spare torque still spins the wheel, as it does in the original model
        close(10 / 0.32 + 1440 / 1.024 / 60, wheel.omega);
    }

    @Test
    void absHoldsBrakeJustUnderGripWithoutLocking() {
        setup.absEnabled = true;
        rolling(10, 0);
        wheel.brakeTorque = 4000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        assertTrue(wheel.absActivated);
        close(-8000 * 0.98, wheel.forceLong);
        close(10 / 0.32, wheel.omega);
    }

    @Test
    void brakingOverGripWithoutAbsLocksTheWheel() {
        rolling(10, 0);
        wheel.brakeTorque = 4000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        assertFalse(wheel.absActivated);
        close(-8000, wheel.forceLong);
        close(10 / 0.32 * 0.9, wheel.omega);
        assertTrue(TyreSim.slipping(setup, wheel));
    }

    @Test
    void engineBrakingOverGripDoesNotLock() {
        rolling(10, 0);
        wheel.brakeTorque = 4000;
        wheel.engineBraking = true;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(-8000, wheel.forceLong);
        close(10 / 0.32, wheel.omega);
    }

    @Test
    void brakeCannotPushMoreThanStopsTheWheelThisStep() {
        rolling(0.01, 0);
        wheel.brakeTorque = 1000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        // 250 kg * 0.4 * 0.01 m/s / (1/60 s) = 60 N
        close(-60, wheel.forceLong);
    }

    @Test
    void sidewaysSlipGivesCorneringForceAgainstTheSlide() {
        setup.corneringStiffness = 10000;
        rolling(10, 0.1);
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        double slip = Math.atan(0.1 / 10);
        close(slip, wheel.slipAngle);
        close(-slip * 10000, wheel.forceLat);
    }

    @Test
    void corneringForceIsCappedAtWhatStopsTheSlideThisStep() {
        rolling(10, 0.1);
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        // stiffness 100000 asks ~1000 N; 250 kg * 0.4 * 0.1 m/s * 60 = 600 N stops it
        close(-600, wheel.forceLat);
    }

    @Test
    void slipGraphReplacesStiffness() {
        setup.lateralSlipGraph = Curves.of(0, 0, 2, 3000, 10, 5000);
        setup.lateralSlipGraphMultiplier = 0.5f;
        rolling(10, -1);
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        double degrees = Math.toDegrees(Math.atan(0.1));
        close((3000 + (degrees - 2) / 8 * 2000) * 0.5, wheel.forceLat);
    }

    @Test
    void frictionCircleScalesBothForcesTogether() {
        rolling(10, 0.8);
        wheel.driveTorque = 2400;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        // asked: 7500 N forward, min(100000 * atan(0.08), 250 * 0.4 * 0.8 * 60 = 4800) = 4800 N sideways
        double length = Math.hypot(7500, 4800);
        close(7500 * 8000 / length, wheel.forceLong);
        close(-4800 * 8000 / length, wheel.forceLat);
        close(8000, Math.hypot(wheel.forceLong, wheel.forceLat));
    }

    @Test
    void airborneWheelKeepsSpinningUnderTheBrake() {
        wheel.load = 0;
        wheel.inContact = false;
        wheel.omega = 20;
        wheel.brakeTorque = 5000;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        assertEquals(20, wheel.omega, 1e-12);
        assertEquals(0, wheel.forceLong, 1e-12);
        assertEquals(0, wheel.forceLat, 1e-12);
    }

    @Test
    void airborneWheelSpinsUpFromDriveUntilTheLimit() {
        wheel.load = 0;
        wheel.inContact = false;
        wheel.omega = 20;
        wheel.driveTorque = 100;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(20 + 100 / 1.024 / 60, wheel.omega);

        wheel.omega = 31;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        assertEquals(31, wheel.omega, 1e-12);
    }

    @Test
    void slipAngleIgnoresDirectionOfTravel() {
        assertEquals(Math.atan(0.1), TyreSim.slipAngle(1, 10), 1e-12);
        assertEquals(Math.atan(0.1), TyreSim.slipAngle(-1, -10), 1e-12);
        assertEquals(0, TyreSim.slipAngle(0.0004, 10), 1e-12);
    }

    @Test
    void externalTorquesOverrideOrAddForOneStep() {
        setup.externalTorqueCombineMethod = TorqueCombineMethod.OVERRIDE;
        rolling(10, 0);
        wheel.driveTorque = 1000;
        wheel.externalDriveTorque = 320;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(1000, wheel.forceLong);

        setup.externalTorqueCombineMethod = TorqueCombineMethod.ADDITIVE;
        rolling(10, 0);
        wheel.driveTorque = 320;
        wheel.externalDriveTorque = 320;
        TyreSim.simulate(setup, TyreSim.slipGraph(setup), wheel, DT);
        close(2000, wheel.forceLong);
        assertEquals(0, wheel.externalDriveTorque, 1e-12);
    }
}
