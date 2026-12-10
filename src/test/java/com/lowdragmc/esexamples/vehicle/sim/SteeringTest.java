package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.entitystudio.core.curve.RichCurve;
import org.junit.jupiter.api.Test;

/** Wheel angles from the steering input. Positive input and angles are to the right; wheel side +1 is the right. */
class SteeringTest {

    private static final double EPS = 1e-9;
    private static final double RIGHT = 0.8;
    private static final double LEFT = -0.8;

    @Test
    void singleAngleTurnsEveryWheelAlike() {
        VehicleSteeringSettings s = new VehicleSteeringSettings();
        s.steeringType = SteeringType.SINGLE_ANGLE;
        assertEquals(20, SteeringSim.steeringAngle(s, null, 0.5, 40, RIGHT), EPS);
        assertEquals(20, SteeringSim.steeringAngle(s, null, 0.5, 40, LEFT), EPS);
    }

    @Test
    void angleRatioTurnsTheOuterWheelLess() {
        VehicleSteeringSettings s = new VehicleSteeringSettings();
        s.steeringType = SteeringType.ANGLE_RATIO;
        s.angleRatio = 0.7f;
        assertEquals(20, SteeringSim.steeringAngle(s, null, 0.5, 40, RIGHT), EPS);
        assertEquals(20 * 0.7f, SteeringSim.steeringAngle(s, null, 0.5, 40, LEFT), 1e-6);
        assertEquals(-20, SteeringSim.steeringAngle(s, null, -0.5, 40, LEFT), EPS);
        assertEquals(-20 * 0.7f, SteeringSim.steeringAngle(s, null, -0.5, 40, RIGHT), 1e-6);
    }

    @Test
    void ackermannTurnsTheInnerWheelMoreAndReachesTheMaxAngle() {
        VehicleSteeringSettings s = new VehicleSteeringSettings();
        s.steeringType = SteeringType.ACKERMANN;
        SteeringSim.Ackermann linkage = new SteeringSim.Ackermann(1.6, 2.7);
        assertTrue(linkage.maxAngle() > 0);

        double inner = SteeringSim.steeringAngle(s, linkage, 1, 40, RIGHT);
        double outer = SteeringSim.steeringAngle(s, linkage, 1, 40, LEFT);
        assertEquals(40, inner, 1e-9);
        assertTrue(outer > 0 && outer < inner, "outer " + outer);

        // mirrored for a left turn
        assertEquals(-inner, SteeringSim.steeringAngle(s, linkage, -1, 40, LEFT), 1e-9);
        assertEquals(-outer, SteeringSim.steeringAngle(s, linkage, -1, 40, RIGHT), 1e-9);

        assertEquals(0, SteeringSim.steeringAngle(s, linkage, 0, 40, RIGHT), 1e-9);
        assertEquals(0, SteeringSim.steeringAngle(s, linkage, 0, 40, LEFT), 1e-9);

        double halfInner = SteeringSim.steeringAngle(s, linkage, 0.5, 40, RIGHT);
        double halfOuter = SteeringSim.steeringAngle(s, linkage, 0.5, 40, LEFT);
        assertTrue(halfInner > halfOuter && halfOuter > 0);
        assertTrue(halfInner < inner);
    }

    @Test
    void steeringFadesWithSpeed() {
        VehicleSteeringSettings s = new VehicleSteeringSettings();
        s.steeringCurve = Curves.of(0, 2, 10, 1, 20, 0.5f);
        Curves.Graph graph = SteeringSim.speedGraph(s);
        assertEquals(1, SteeringSim.speedScale(graph, 0), EPS);
        assertEquals(0.75, SteeringSim.speedScale(graph, 5), EPS);
        assertEquals(0.25, SteeringSim.speedScale(graph, 30), EPS);
        // reversing reads the first key
        assertEquals(1, SteeringSim.speedScale(graph, -5), EPS);
        s.steeringCurve = new RichCurve();
        assertEquals(1, SteeringSim.speedScale(SteeringSim.speedGraph(s), 30), EPS);
        // a curve ending at zero would loop forever in Unreal; here it leaves full steering
        s.steeringCurve = Curves.of(0, 0.5f);
        assertEquals(1, SteeringSim.speedScale(SteeringSim.speedGraph(s), 30), EPS);
    }

    @Test
    void defaultSpeedCurveIsTheOriginalInMetresPerSecond() {
        Curves.Graph graph = SteeringSim.speedGraph(new VehicleSteeringSettings());
        // 0, 20, 60, 120 mph keep 1, 0.8, 0.4, 0.3 of the steering
        assertEquals(0.8, SteeringSim.speedScale(graph, 20 * 0.44704), 1e-5);
        assertEquals(0.4, SteeringSim.speedScale(graph, 60 * 0.44704), 1e-5);
        assertEquals(0.3, SteeringSim.speedScale(graph, 120 * 0.44704), 1e-5);
    }
}
