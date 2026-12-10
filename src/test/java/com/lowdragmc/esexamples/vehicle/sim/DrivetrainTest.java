package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Engine, gearbox and differential. */
class DrivetrainTest {

    private static final double DT = 1.0 / 60.0;
    private static final double EPS = 1e-9;
    /** The torque curve is sampled in float, as Unreal samples it. */
    private static final double TORQUE_EPS = 1e-3;

    /** Curve 200 N m at 0, 400 at 3000, 300 at 6000; scaled so its peak is 500 N m. Idle 800, limit 6000. */
    private static VehicleEngineSettings engine() {
        VehicleEngineSettings e = new VehicleEngineSettings();
        e.torqueCurve = Curves.of(0, 200, 3000, 400, 6000, 300);
        e.maxTorque = 500;
        e.maxRPM = 6000;
        e.engineIdleRPM = 800;
        e.engineRevUpMOI = 5;
        e.engineRevDownRate = 600;
        return e;
    }

    private static float[] graph(VehicleEngineSettings e) {
        return Curves.normalised(e.torqueCurve, e.maxRPM);
    }

    @Test
    void torqueFollowsTheCurveScaledToMaxTorque() {
        VehicleEngineSettings e = engine();
        float[] graph = graph(e);
        // 0..6000 in twenty steps of 300, the keys on the steps, so the samples trace the curve exactly
        assertEquals(21, graph.length);
        assertEquals(300.0 / 400 * 500, EngineSim.torqueFromRPM(e, graph, 1500, true), TORQUE_EPS);
        assertEquals(500, EngineSim.torqueFromRPM(e, graph, 3000, true), TORQUE_EPS);
        // below idle the curve is read at idle
        assertEquals((200 + 800.0 / 3000 * 200) / 400 * 500, EngineSim.torqueFromRPM(e, graph, 400, true), TORQUE_EPS);
        assertEquals(200.0 / 400 * 500, EngineSim.torqueFromRPM(e, graph, 0, false), TORQUE_EPS);
        // nothing at the rev limit
        assertEquals(0, EngineSim.torqueFromRPM(e, graph, 6000, true), EPS);
    }

    @Test
    void aKinkBetweenSamplesIsCutAsUnrealCutsIt() {
        VehicleEngineSettings e = engine();
        e.torqueCurve = Curves.of(0, 200, 3100, 400, 6000, 300);
        float[] graph = graph(e);
        // 3100 falls between the samples at 3000 and 3300, so the peak is never read
        double at3000 = 200 + 3000.0 / 3100 * 200;
        double at3300 = 400 - 200.0 / 2900 * 100;
        double expected = (at3000 + (at3300 - at3000) / 3) / 400 * 500;
        assertEquals(expected, EngineSim.torqueFromRPM(e, graph, 3100, true), TORQUE_EPS);
    }

    @Test
    void noCurveNoTorque() {
        VehicleEngineSettings e = new VehicleEngineSettings();
        assertEquals(0, EngineSim.torqueFromRPM(e, graph(e), 2000, true), EPS);
    }

    @Test
    void outOfGearTheEngineRevsAgainstItsInertiaAndFallsBack() {
        VehicleEngineSettings e = engine();
        VehicleState st = new VehicleState(0);
        double idle = 800 * Math.PI / 30;
        double max = 6000 * Math.PI / 30;
        st.engineOmega = 2000 * Math.PI / 30;
        st.engineRPM = 2000;
        EngineSim.setThrottle(st, 1);
        EngineSim.setEngineRPM(e, st, true, 0);
        EngineSim.simulate(e, graph(e), st, DT);
        double torque = (200 + 2000.0 / 3000 * 200) / 400 * 500;
        double omega = 2000 * Math.PI / 30 + torque * DT / 5;
        double x = (omega - 0.5 * idle) / max;
        omega -= 600 * x * x * DT;
        assertEquals(omega, st.engineOmega, 1e-6);
        assertEquals(omega * 30 / Math.PI, st.engineRPM, 1e-5);
        assertTrue(st.engineFreeRunning);
    }

    @Test
    void inGearTheEngineChasesTheWheels() {
        VehicleEngineSettings e = engine();
        VehicleState st = new VehicleState(0);
        st.engineOmega = 1000 * Math.PI / 30;
        EngineSim.setEngineRPM(e, st, false, -3000);
        EngineSim.simulate(e, graph(e), st, DT);
        double target = 3000 * Math.PI / 30;
        double start = 1000 * Math.PI / 30;
        assertEquals(start + (target - start) * 4 * DT, st.engineOmega, 1e-9);
    }

    @Test
    void theEngineNeverDropsBelowIdle() {
        VehicleEngineSettings e = engine();
        VehicleState st = new VehicleState(0);
        EngineSim.setEngineRPM(e, st, false, 100);
        assertEquals(800 * Math.PI / 30, st.engineTargetSpeed, EPS);
        EngineSim.simulate(e, graph(e), st, DT);
        assertEquals(800, st.engineRPM, 1e-9);
    }

    @Test
    void throttleIsClamped() {
        VehicleState st = new VehicleState(0);
        EngineSim.setThrottle(st, 1.5);
        assertEquals(1, st.engineThrottle, EPS);
        EngineSim.setThrottle(st, -1);
        assertEquals(0, st.engineThrottle, EPS);
    }

    /** Defaults: four forward gears 2.85 2.02 1.35 1.0, one reverse 2.86, final 3.08, up 4500, down 2000, 0.4 s. */
    private static VehicleTransmissionSettings gearbox() {
        return new VehicleTransmissionSettings();
    }

    private static VehicleState inGear(int gear) {
        VehicleState st = new VehicleState(0);
        st.currentGear = gear;
        st.targetGear = gear;
        return st;
    }

    @Test
    void gearRatiosIncludeTheFinalDrive() {
        VehicleTransmissionSettings t = gearbox();
        assertEquals(2.85f * 3.08f, TransmissionSim.gearRatio(t, 1), 1e-5);
        assertEquals(1.0f * 3.08f, TransmissionSim.gearRatio(t, 4), 1e-5);
        assertEquals(-2.86f * 3.08f, TransmissionSim.gearRatio(t, -1), 1e-5);
        assertEquals(0, TransmissionSim.gearRatio(t, 0), EPS);
        assertEquals(TransmissionSim.gearRatio(t, 4), TransmissionSim.gearRatio(t, 9), EPS);
        assertEquals(-1, TransmissionSim.clampGear(t, -5));
    }

    @Test
    void automaticShiftsUpThroughNeutral() {
        VehicleTransmissionSettings t = gearbox();
        VehicleState st = inGear(2);
        st.transmissionEngineRPM = 4600;
        TransmissionSim.simulate(t, st, true, DT);
        assertEquals(3, st.targetGear);
        assertEquals(0, st.currentGear);
        assertTrue(TransmissionSim.outOfGear(st));
        // 0.4 s at 60 steps a second: the step that started the shift counts as the first of 24
        st.transmissionEngineRPM = 3000;
        for (int i = 1; i < 23; i++) {
            TransmissionSim.simulate(t, st, true, DT);
        }
        assertEquals(0, st.currentGear);
        for (int i = 0; i < 2; i++) {
            TransmissionSim.simulate(t, st, true, DT);
        }
        assertEquals(3, st.currentGear);
        assertFalse(TransmissionSim.outOfGear(st));
    }

    @Test
    void automaticShiftsDownButNotIntoNeutral() {
        VehicleTransmissionSettings t = gearbox();
        VehicleState st = inGear(3);
        st.transmissionEngineRPM = 1900;
        TransmissionSim.simulate(t, st, true, DT);
        assertEquals(2, st.targetGear);

        st = inGear(1);
        st.transmissionEngineRPM = 1000;
        TransmissionSim.simulate(t, st, true, DT);
        assertEquals(1, st.targetGear);
        assertEquals(1, st.currentGear);
    }

    @Test
    void noShiftWhileNotAllowed() {
        VehicleTransmissionSettings t = gearbox();
        VehicleState st = inGear(2);
        st.transmissionEngineRPM = 5000;
        st.allowedToChangeGear = false;
        TransmissionSim.simulate(t, st, true, DT);
        assertEquals(2, st.targetGear);
        assertEquals(2, st.currentGear);
    }

    @Test
    void manualGearboxNeverShiftsOnItsOwn() {
        VehicleTransmissionSettings t = gearbox();
        VehicleState st = inGear(2);
        st.transmissionEngineRPM = 5000;
        TransmissionSim.simulate(t, st, false, DT);
        assertEquals(2, st.currentGear);
        TransmissionSim.changeUp(t, st);
        assertEquals(3, st.targetGear);
        assertEquals(0, st.currentGear);
    }

    @Test
    void immediateShiftSkipsNeutral() {
        VehicleTransmissionSettings t = gearbox();
        VehicleState st = inGear(0);
        TransmissionSim.setGear(t, st, -1, true);
        assertEquals(-1, st.currentGear);
        assertEquals(-1, st.targetGear);
    }

    private static List<WheelSetup> fourWheels() {
        WheelSetup fl = new WheelSetup();
        fl.axleType = AxleType.FRONT;
        WheelSetup fr = new WheelSetup();
        fr.axleType = AxleType.FRONT;
        WheelSetup rl = new WheelSetup();
        rl.axleType = AxleType.REAR;
        WheelSetup rr = new WheelSetup();
        rr.axleType = AxleType.REAR;
        return List.of(fl, fr, rl, rr);
    }

    @Test
    void rearWheelDrive() {
        VehicleDifferentialSettings d = new VehicleDifferentialSettings();
        d.differentialType = DifferentialType.REAR_WHEEL_DRIVE;
        List<WheelSetup> wheels = fourWheels();
        boolean[] powered = Differential.powered(d, wheels);
        assertArrayEquals(new boolean[] {false, false, true, true}, powered);
        assertArrayEquals(new double[] {0, 0, 0.5, 0.5}, Differential.torqueRatios(d, wheels, powered), EPS);
    }

    @Test
    void frontWheelDrive() {
        VehicleDifferentialSettings d = new VehicleDifferentialSettings();
        d.differentialType = DifferentialType.FRONT_WHEEL_DRIVE;
        List<WheelSetup> wheels = fourWheels();
        boolean[] powered = Differential.powered(d, wheels);
        assertArrayEquals(new boolean[] {true, true, false, false}, powered);
        assertArrayEquals(new double[] {0.5, 0.5, 0, 0}, Differential.torqueRatios(d, wheels, powered), EPS);
    }

    @Test
    void allWheelDriveSplitsByTheFrontRearSplit() {
        VehicleDifferentialSettings d = new VehicleDifferentialSettings();
        d.differentialType = DifferentialType.ALL_WHEEL_DRIVE;
        d.frontRearSplit = 0.7f;
        List<WheelSetup> wheels = fourWheels();
        boolean[] powered = Differential.powered(d, wheels);
        assertArrayEquals(new boolean[] {true, true, true, true}, powered);
        assertArrayEquals(new double[] {0.15, 0.15, 0.35, 0.35}, Differential.torqueRatios(d, wheels, powered), 1e-6);
    }

    @Test
    void perWheelDriveSharesEvenlyAmongDrivenWheels() {
        VehicleDifferentialSettings d = new VehicleDifferentialSettings();
        d.differentialType = DifferentialType.UNDEFINED;
        List<WheelSetup> wheels = fourWheels();
        wheels.get(0).affectedByEngine = true;
        wheels.get(2).affectedByEngine = true;
        wheels.get(3).affectedByEngine = true;
        boolean[] powered = Differential.powered(d, wheels);
        assertArrayEquals(new boolean[] {true, false, true, true}, powered);
        double third = 1.0 / 3;
        assertArrayEquals(new double[] {third, 0, third, third}, Differential.torqueRatios(d, wheels, powered), EPS);
    }
}
