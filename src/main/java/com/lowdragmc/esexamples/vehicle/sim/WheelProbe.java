package com.lowdragmc.esexamples.vehicle.sim;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Finds the ground under one wheel: a ray or a sphere swept down the suspension axis against the world's boxes.
 *
 * <p>Our climbing rule on top of that: the probe starts high enough to see a step up to {@code maxClimb} above the
 * wheel's lowest point (plus {@link #CLIMB_MARGIN}, so a step of exactly that height is seen). A step within that
 * height is ground under the wheel: where the probe meets its edge or side rather than its top, the hit's normal is
 * the body's up, so the suspension's hard stop lifts the body straight up onto the step over several steps and the
 * tyre drives along the car's nose. With the edge's own slanted normal the hard stop pushed the car back and turned its
 * forward speed into a leap: in the world's gravity a car meeting a half slab at 20 km/h pitched up 40 to 70 degrees
 * or went over, and a rear-driven car stalled with its back wheels against the step. A wall is ignored, so the wheel
 * keeps reading the ground in front of it and the body's own collision decides what happens there: a box the probe
 * starts inside, one whose edge is higher than the limit, and one with such a box on top of it or with no room for a
 * wheel under that, however low its own top. Taken for a step, a wall beside the car lifted the wheel that brushed it a
 * block at a time, over any height. With {@code maxClimb} 0 an edge keeps its own normal, as in Unreal.
 *
 * <p>A rigid body the world offers besides its boxes ({@link BlockBoxes#probeBodies}) is met as Unreal's trace meets
 * one, with its own normal, since its faces need not be level; but its side, met higher than the limit, is a wall too.
 *
 * @implNote Unreal's trace (ChaosWheeledVehicleMovementComponent.cpp:235-245, 478-499;
 *     {@code UpdateWorldRaycastLocation}, SuspensionSystem.h:164-172) runs from {@code rest - axis * MaxRaise} (raised
 *     a further radius for a sphere) to {@code rest + axis * (MaxDrop + radius)}. That end is kept for both shapes, so
 *     a sphere still finds ground up to one radius below where the tyre could reach, as in Unreal. The start is raised
 *     by our rule only; {@link WheelHit#distance} is still measured from Unreal's start. Unreal reports a hit at the
 *     start when its trace begins inside something; here that box is skipped instead (the climbing rule above).
 */
public final class WheelProbe {

    /** Extra height above {@code maxClimb} the probe starts at, metres; ours. */
    public static final double CLIMB_MARGIN = 0.01;

    /** How far above the wheel's lowest point the ground under a wall may be, the tyre pressed into it, metres. */
    private static final double SUNK = 0.1;

    /** The least of a normal's rise at which it is a box's top. */
    private static final double LEVEL = 1 - 1e-9;

    /**
     * The least of a normal's rise at which a rigid body is driven up however high it is met, 15 degrees off level. An
     * edge brushed by a tyre is steeper; so is a steeper slope, but that is met as high as an edge only at great speed.
     */
    public static final double SLOPE = 0.966;

    private static final double TOUCHING = 1e-6;

    private WheelProbe() {}

    /**
     * Probes for one wheel and fills {@code out}.
     *
     * @param currentOffset the wheel centre above its resting position as of the last step, metres
     * @param maxClimb tallest step the wheel climbs, metres
     */
    public static void probe(WheelSetup s, BodyState body, double currentOffset, double maxClimb, BlockBoxes world,
            WheelHit out) {
        out.reset();
        Vector3d rest = body.toWorldPoint(new Vector3d(s.restPosition.x, s.restPosition.y, s.restPosition.z),
                new Vector3d());
        Vector3d down = body.toWorldVector(new Vector3d(s.suspensionAxis.x, s.suspensionAxis.y, s.suspensionAxis.z),
                new Vector3d());
        if (down.lengthSquared() < VehicleSimulation.SMALL_NUMBER) {
            return;
        }
        down.normalize();
        double radius = s.wheelRadius;
        boolean sphere = s.sweepShape == SweepShape.SPHERECAST;
        double offset = Math.max(-s.suspensionMaxDrop, Math.min(s.suspensionMaxRaise, currentOffset));
        double climb = maxClimb + CLIMB_MARGIN;
        double nominalStart = sphere ? s.suspensionMaxRaise + radius : s.suspensionMaxRaise;
        double startHeight = sphere
                ? Math.max(nominalStart, offset + climb)
                : Math.max(nominalStart, offset - radius + climb);
        Vector3d start = new Vector3d(rest).fma(-startHeight, down);
        Vector3d end = new Vector3d(rest).fma((double) s.suspensionMaxDrop + radius, down);

        double grow = sphere ? radius : 0;
        double minX = Math.min(start.x, end.x) - grow;
        double minY = Math.min(start.y, end.y) - grow;
        double minZ = Math.min(start.z, end.z) - grow;
        double maxX = Math.max(start.x, end.x) + grow;
        double maxY = Math.max(start.y, end.y) + grow;
        double maxZ = Math.max(start.z, end.z) + grow;

        double lowest = offset - radius;
        double highestEdge = maxClimb > 0 ? lowest + climb : Double.MAX_VALUE;
        Ground ground = new Ground(start, end, grow, rest, down, highestEdge, 2 * radius);
        world.collect(minX, minY, minZ, maxX, maxY, maxZ, ground);
        // where along the probe the wheel would be lifted by more than it sinks in
        double lifted = (startHeight - (sphere ? offset : lowest) - SUNK) / (startHeight + s.suspensionMaxDrop + radius);
        while (ground.found && (ground.best.normal.y < LEVEL || ground.best.t < lifted) && ground.isUnderAWall()) {
            ground.passBy();
            world.collect(minX, minY, minZ, maxX, maxY, maxZ, ground);
        }
        SweepMath.Hit best = ground.best;
        double friction = ground.friction;
        // a rigid body nearer than the blocks: its own normal, whatever it is, since its faces need not be level
        SweepMath.Hit candidate = ground.candidate;
        boolean onABody = world.probeBodies(start, end, grow, startHeight - highestEdge, candidate)
                && (!ground.found || candidate.t < best.t);
        if (onABody) {
            best = candidate;
            friction = 1;
        } else if (!ground.found) {
            return;
        }
        out.blockingHit = true;
        out.friction = friction;
        out.normal.set(best.normal);
        if (!onABody && maxClimb > 0 && best.normal.y < LEVEL) {
            // a step's edge or side, not its top: ground all the same, under the wheel (see the class comment)
            body.up(out.normal);
        }
        out.impactPoint.set(best.point);
        if (sphere) {
            out.location.set(start).lerp(end, best.t);
            out.target.set(out.location);
        } else {
            out.location.set(best.point);
            out.target.set(body.up(new Vector3d())).mul(radius).add(best.point);
        }
        double heightAboveRest = new Vector3d(out.location).sub(rest).dot(down) * -1;
        out.distance = nominalStart - heightAboveRest;
    }

    /** The nearest of the world's boxes that is ground to a wheel, and the walls passed over for it. */
    private static final class Ground implements BlockBoxes.Visitor {

        final SweepMath.Hit candidate = new SweepMath.Hit();
        final SweepMath.Hit best = new SweepMath.Hit();
        boolean found;
        double friction;

        private final Vector3dc start;
        private final Vector3dc end;
        private final double radius;
        private final Vector3dc rest;
        private final Vector3dc down;
        private final double highestEdge;
        private final double room;
        private final double[] box = new double[6];

        @Nullable
        private List<double[]> walls;

        /**
         * @param highestEdge how high above {@code rest} the edge of a step may be, against {@code down}
         * @param room how much room a wheel needs over what it stands on
         */
        Ground(Vector3dc start, Vector3dc end, double radius, Vector3dc rest, Vector3dc down, double highestEdge,
                double room) {
            this.start = start;
            this.end = end;
            this.radius = radius;
            this.rest = rest;
            this.down = down;
            this.highestEdge = highestEdge;
            this.room = room;
        }

        @Override
        public void box(double x0, double y0, double z0, double x1, double y1, double z1, double boxFriction) {
            if (isWall(x0, y0, z0, x1, y1, z1)) {
                return;
            }
            int result = radius > 0
                    ? SweepMath.sweepSphere(start, end, radius, x0, y0, z0, x1, y1, z1, candidate)
                    : SweepMath.raycast(start, end, x0, y0, z0, x1, y1, z1, candidate);
            if (result == SweepMath.START_OVERLAP
                    || result == SweepMath.HIT && candidate.normal.y < LEVEL
                            && rest.dot(down) - candidate.point.dot(down) > highestEdge) {
                addWall(new double[] {x0, y0, z0, x1, y1, z1});
            } else if (result == SweepMath.HIT && (!found || candidate.t < best.t)) {
                found = true;
                best.t = candidate.t;
                best.normal.set(candidate.normal);
                best.point.set(candidate.point);
                friction = boxFriction;
                box[0] = x0;
                box[1] = y0;
                box[2] = z0;
                box[3] = x1;
                box[4] = y1;
                box[5] = z1;
            }
        }

        /** Whether a wall stands on what was found where the wheel would, or so low over it that no wheel fits. */
        boolean isUnderAWall() {
            if (walls == null) {
                return false;
            }
            Vector3d at = best.point;
            for (double[] wall : walls) {
                if (at.x >= wall[0] - TOUCHING && at.x <= wall[3] + TOUCHING
                        && at.y >= wall[1] - room && at.y <= wall[4] + TOUCHING
                        && at.z >= wall[2] - TOUCHING && at.z <= wall[5] + TOUCHING) {
                    return true;
                }
            }
            return false;
        }

        /** What was found is a part of the wall on it: to be looked past. */
        void passBy() {
            addWall(box.clone());
            found = false;
        }

        private void addWall(double[] wall) {
            if (walls == null) {
                walls = new ArrayList<>(4);
            }
            walls.add(wall);
        }

        private boolean isWall(double x0, double y0, double z0, double x1, double y1, double z1) {
            if (walls != null) {
                for (double[] wall : walls) {
                    if (wall[0] == x0 && wall[1] == y0 && wall[2] == z0
                            && wall[3] == x1 && wall[4] == y1 && wall[5] == z1) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
