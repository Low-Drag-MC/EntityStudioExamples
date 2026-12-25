package com.lowdragmc.esexamples.vehicle.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.DoubleFunction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Sphere sweeps and rays against boxes, and the wheel probe built on them. */
class SweepAndProbeTest {

    private static final double EPS = 1e-9;

    private static int sphere(double x, double z, double r, SweepMath.Hit hit) {
        // straight down from y 3 to y -1 against the unit box [0,1]^3
        return SweepMath.sweepSphere(new Vector3d(x, 3, z), new Vector3d(x, -1, z), r, 0, 0, 0, 1, 1, 1, hit);
    }

    @Test
    void sphereLandsOnAFace() {
        SweepMath.Hit hit = new SweepMath.Hit();
        assertEquals(SweepMath.HIT, sphere(0.5, 0.5, 0.5, hit));
        // the centre stops 0.5 above the top face, at y 1.5: (3 - 1.5) / 4 of the way
        assertEquals(0.375, hit.t, EPS);
        assertEquals(new Vector3d(0, 1, 0), hit.normal);
        assertEquals(0.5, hit.point.x, EPS);
        assertEquals(1, hit.point.y, EPS);
    }

    @Test
    void sphereCatchesAnEdge() {
        SweepMath.Hit hit = new SweepMath.Hit();
        assertEquals(SweepMath.HIT, sphere(-0.3, 0.5, 0.5, hit));
        // 0.3 to the side of the edge at y 1: touches when the centre is 0.4 above it
        assertEquals((3 - 1.4) / 4, hit.t, 1e-9);
        assertEquals(-0.6, hit.normal.x, 1e-9);
        assertEquals(0.8, hit.normal.y, 1e-9);
        assertEquals(0, hit.normal.z, 1e-9);
        assertEquals(0, hit.point.x, 1e-9);
        assertEquals(1, hit.point.y, 1e-9);
    }

    @Test
    void sphereCatchesACorner() {
        SweepMath.Hit hit = new SweepMath.Hit();
        assertEquals(SweepMath.HIT, sphere(-0.3, -0.2, 0.5, hit));
        double above = Math.sqrt(0.25 - 0.09 - 0.04);
        assertEquals((3 - 1 - above) / 4, hit.t, 1e-9);
        assertEquals(-0.3 / 0.5, hit.normal.x, 1e-9);
        assertEquals(above / 0.5, hit.normal.y, 1e-9);
        assertEquals(-0.2 / 0.5, hit.normal.z, 1e-9);
    }

    @Test
    void sphereMissesPastACornerInsideTheGrownBox() {
        SweepMath.Hit hit = new SweepMath.Hit();
        // within the box grown by the radius, but 0.566 from the vertical edge
        assertEquals(SweepMath.MISS, sphere(-0.4, -0.4, 0.5, hit));
        assertEquals(SweepMath.MISS, sphere(-0.6, 0.5, 0.5, hit));
    }

    @Test
    void sphereAlreadyInsideIsAnOverlapAndTouchingIsAHit() {
        SweepMath.Hit hit = new SweepMath.Hit();
        Vector3d end = new Vector3d(0.5, -1, 0.5);
        assertEquals(SweepMath.START_OVERLAP,
                SweepMath.sweepSphere(new Vector3d(0.5, 1.2, 0.5), end, 0.5, 0, 0, 0, 1, 1, 1, hit));
        assertEquals(SweepMath.HIT,
                SweepMath.sweepSphere(new Vector3d(0.5, 1.5, 0.5), end, 0.5, 0, 0, 0, 1, 1, 1, hit));
        assertEquals(0, hit.t, EPS);
    }

    @Test
    void rayHitsMissesAndStartsInside() {
        SweepMath.Hit hit = new SweepMath.Hit();
        Vector3d end = new Vector3d(0.5, -1, 0.5);
        assertEquals(SweepMath.HIT, SweepMath.raycast(new Vector3d(0.5, 3, 0.5), end, 0, 0, 0, 1, 1, 1, hit));
        assertEquals(0.5, hit.t, EPS);
        assertEquals(new Vector3d(0, 1, 0), hit.normal);
        assertEquals(1, hit.point.y, EPS);

        assertEquals(SweepMath.HIT, SweepMath.raycast(new Vector3d(0.5, 1, 0.5), end, 0, 0, 0, 1, 1, 1, hit));
        assertEquals(0, hit.t, EPS);
        assertEquals(SweepMath.START_OVERLAP,
                SweepMath.raycast(new Vector3d(0.5, 0.5, 0.5), end, 0, 0, 0, 1, 1, 1, hit));
        assertEquals(SweepMath.MISS,
                SweepMath.raycast(new Vector3d(1.5, 3, 0.5), new Vector3d(1.5, -1, 0.5), 0, 0, 0, 1, 1, 1, hit));

        // sideways into the -x face
        assertEquals(SweepMath.HIT,
                SweepMath.raycast(new Vector3d(-1, 0.5, 0.5), new Vector3d(3, 0.5, 0.5), 0, 0, 0, 1, 1, 1, hit));
        assertEquals(0.25, hit.t, EPS);
        assertEquals(new Vector3d(-1, 0, 0), hit.normal);
    }

    /** A 0.32 m wheel resting 0.18 m below a body origin. */
    private static WheelSetup wheel(SweepShape shape) {
        WheelSetup w = new WheelSetup();
        w.restPosition.set(0, -0.18f, 0);
        w.sweepShape = shape;
        return w;
    }

    private static BodyState bodyAt(double y) {
        BodyState b = new BodyState();
        b.position.set(0, y, 0);
        return b;
    }

    @Test
    void flatGroundUnderARestingWheel() {
        for (SweepShape shape : SweepShape.values()) {
            WheelHit hit = new WheelHit();
            // origin 0.5: the wheel centre rests at 0.32, the tyre on the floor
            WheelProbe.probe(wheel(shape), bodyAt(0.5), 0, 0.5, TestCars.floor(0.7), hit);
            assertTrue(hit.blockingHit, shape.name());
            assertEquals(0.1 + 0.32, hit.distance, 1e-6, shape.name());
            assertEquals(0.7, hit.friction, EPS);
            assertEquals(1, hit.normal.y, 1e-9);
            assertEquals(0, hit.impactPoint.y, 1e-9);
            assertEquals(0.32, hit.target.y, 1e-6, shape.name());
        }
    }

    @Test
    void compressedWheelReadsAShorterProbe() {
        WheelHit hit = new WheelHit();
        WheelProbe.probe(wheel(SweepShape.RAYCAST), bodyAt(0.45), 0.05, 0.5, TestCars.floor(1), hit);
        assertEquals(0.37, hit.distance, 1e-6);
    }

    @Test
    void groundOutOfReachIsNotFound() {
        for (SweepShape shape : SweepShape.values()) {
            WheelHit hit = new WheelHit();
            // the tyre can drop to 0.32 - 0.1 - 0.32 = -0.1 below its rest centre; the probe reaches its own end only
            WheelProbe.probe(wheel(shape), bodyAt(0.5 + 0.11 + (shape == SweepShape.SPHERECAST ? 0.32 : 0)), -0.1,
                    0.5, TestCars.floor(1), hit);
            assertFalse(hit.blockingHit, shape.name());
        }
    }

    @Test
    void halfSlabUnderTheWheelIsGround() {
        for (SweepShape shape : SweepShape.values()) {
            WheelHit hit = new WheelHit();
            BlockBoxes world = TestCars.floorWith(1, new double[] {-1, 0, -1, 1, 0.5, 1});
            WheelProbe.probe(wheel(shape), bodyAt(0.5), 0, 0.5, world, hit);
            assertTrue(hit.blockingHit, shape.name());
            assertEquals(0.5, hit.impactPoint.y, 1e-9, shape.name());
            // the slab top is 0.5 above the tyre's resting bottom: far shorter than the full-raise length
            assertEquals(0.42 - 0.5, hit.distance, 1e-6, shape.name());
        }
    }

    /** The sphere meets a slab's edge ahead before its top: ground under the wheel, with the body's up for a normal. */
    @Test
    void sphereMeetsTheEdgeOfAHalfSlabAhead() {
        WheelHit hit = new WheelHit();
        BlockBoxes world = TestCars.floorWith(1, new double[] {-1, 0, 0.2, 1, 0.5, 2});
        WheelProbe.probe(wheel(SweepShape.SPHERECAST), bodyAt(0.5), 0, 0.5, world, hit);
        assertTrue(hit.blockingHit);
        double above = Math.sqrt(0.32 * 0.32 - 0.2 * 0.2);
        assertEquals(0.5 + above, hit.location.y, 1e-6);
        assertEquals(0.2, hit.impactPoint.z, 1e-9);
        // the edge itself faces back and up, which would push the car back off the step it is climbing
        assertEquals(1, hit.normal.y, 1e-9);
        assertEquals(0, hit.normal.z, 1e-9);
    }

    /** With no climbing an edge keeps its own normal, as Unreal's sphere reads a kerb. */
    @Test
    void withoutClimbingAnEdgeKeepsItsOwnNormal() {
        WheelHit hit = new WheelHit();
        BlockBoxes world = TestCars.floorWith(1, new double[] {-1, 0, 0.2, 1, 0.2, 2});
        WheelProbe.probe(wheel(SweepShape.SPHERECAST), bodyAt(0.5), 0, 0, world, hit);
        assertTrue(hit.blockingHit);
        double above = Math.sqrt(0.32 * 0.32 - 0.2 * 0.2);
        assertEquals(0.2 + above, hit.location.y, 1e-6);
        assertEquals(above / 0.32, hit.normal.y, 1e-6);
        assertEquals(-0.2 / 0.32, hit.normal.z, 1e-6);
    }

    @Test
    void aFullBlockIsLeftToTheBodysCollision() {
        for (SweepShape shape : SweepShape.values()) {
            WheelHit hit = new WheelHit();
            BlockBoxes world = TestCars.floorWith(1, new double[] {-1, 0, -0.1, 1, 1, 2});
            WheelProbe.probe(wheel(shape), bodyAt(0.5), 0, 0.5, world, hit);
            assertTrue(hit.blockingHit, shape.name());
            assertEquals(0, hit.impactPoint.y, 1e-9, shape.name());
            assertEquals(0.42, hit.distance, 1e-6, shape.name());
        }
    }

    /**
     * However near a big wheel runs along a wall, its tyre in it or only just, the wall's edge is no step to climb:
     * the probe starts above that edge, and meets it where the tyre is not far enough in to start in the wall.
     */
    @Test
    void aWallAlongsideIsNoStep() {
        runsAlong("a block", face -> new double[][] {{face, 0, -1, face + 1, 1, 1}});
    }

    /** Nor is the lower half of a stair with its back to the wheel. */
    @Test
    void aStairsBackAlongsideIsNoStep() {
        runsAlong("a stair's back", face -> new double[][] {
            {face, 0, -1, face + 1, 0.5, 1}, {face, 0.5, -1, face + 0.5, 1, 1}});
    }

    /** Nor a slab with too little room over it for the wheel. */
    @Test
    void aSlabUnderAWallIsNoStep() {
        runsAlong("a slab under a block", face -> new double[][] {
            {face, 0, -1, face + 1, 0.5, 1}, {face, 1, -1, face + 1, 2, 1}});
    }

    private static void runsAlong(String wall, DoubleFunction<double[][]> at) {
        WheelSetup wheel = wheel(SweepShape.SPHERECAST);
        wheel.wheelRadius = 0.6f;
        for (double face = 0.01; face < 0.6; face += 0.005) {
            for (double sunk = 0; sunk < 0.05; sunk += 0.01) {
                WheelHit hit = new WheelHit();
                WheelProbe.probe(wheel, bodyAt(0.78 - sunk), 0, 0.5, TestCars.floorWith(1, at.apply(face)), hit);
                assertTrue(hit.blockingHit);
                assertEquals(0, hit.impactPoint.y, 1e-9, wall + " at " + face + ", the tyre " + sunk + " in the ground");
            }
        }
    }

    /** A block with another on it is no step either, low enough though its top is to a wheel on a kerb beside it. */
    @Test
    void aBlockUnderAnotherIsNoStep() {
        for (double face = 0.01; face < 0.32; face += 0.005) {
            staysOnTheKerb(SweepShape.SPHERECAST, face);
        }
        staysOnTheKerb(SweepShape.RAYCAST, -0.1);
    }

    private static void staysOnTheKerb(SweepShape shape, double face) {
        WheelHit hit = new WheelHit();
        BlockBoxes world = TestCars.floorWith(1,
                new double[] {-1, 0, -1, 0.5, 0.6, 1},
                new double[] {face, 0, -1, face + 1, 1, 1},
                new double[] {face, 1, -1, face + 1, 2, 1},
                new double[] {face, 2, -1, face + 1, 3, 1});
        WheelProbe.probe(wheel(shape), bodyAt(1.1), 0, 0.5, world, hit);
        assertTrue(hit.blockingHit);
        assertEquals(0.6, hit.impactPoint.y, 1e-9, shape + ", the wall at " + face);
    }

    @Test
    void theNearestOfSeveralBoxesWins() {
        WheelHit hit = new WheelHit();
        BlockBoxes world = TestCars.floorWith(0.5,
                new double[] {-1, 0, -1, 1, 0.1, 1}, new double[] {-1, 0, -1, 1, 0.2, 1});
        WheelProbe.probe(wheel(SweepShape.RAYCAST), bodyAt(0.5), 0, 0.5, world, hit);
        assertEquals(0.2, hit.impactPoint.y, 1e-9);
    }
}
