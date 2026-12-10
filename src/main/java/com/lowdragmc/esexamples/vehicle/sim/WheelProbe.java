package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;

/**
 * Finds the ground under one wheel: a ray or a sphere swept down the suspension axis against the world's boxes.
 *
 * <p>Our climbing rule on top of that: the probe starts high enough to see a step up to {@code maxClimb} above the
 * wheel's lowest point (plus {@link #CLIMB_MARGIN}, so a step of exactly that height is seen). A step within that
 * height is ground under the wheel: where the probe meets its edge or side rather than its top, the hit's normal is
 * the body's up, so the suspension's hard stop lifts the body straight up onto the step over several steps and the
 * tyre drives along the car's nose. With the edge's own slanted normal the hard stop pushed the car back and turned its
 * forward speed into a leap: in the world's gravity a car meeting a half slab at 20 km/h pitched up 40 to 70 degrees
 * or went over, and a rear-driven car stalled with its back wheels against the step. A box the probe starts inside (a
 * wall, or a step higher than the limit) is ignored, so the wheel keeps reading the ground in front of it and the
 * body's own collision decides what happens at the wall. With {@code maxClimb} 0 an edge keeps its own normal, as in
 * Unreal.
 *
 * <p>A rigid body the world offers besides its boxes ({@link BlockBoxes#probeBodies}) is met as Unreal's trace meets
 * one, with its own normal: the climbing rule is for blocks, whose tops are level.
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

        SweepMath.Hit candidate = new SweepMath.Hit();
        SweepMath.Hit best = new SweepMath.Hit();
        double[] bestFriction = {1};
        boolean[] found = {false};
        world.collect(minX, minY, minZ, maxX, maxY, maxZ, (x0, y0, z0, x1, y1, z1, friction) -> {
            int result = sphere
                    ? SweepMath.sweepSphere(start, end, radius, x0, y0, z0, x1, y1, z1, candidate)
                    : SweepMath.raycast(start, end, x0, y0, z0, x1, y1, z1, candidate);
            if (result == SweepMath.HIT && (!found[0] || candidate.t < best.t)) {
                found[0] = true;
                best.t = candidate.t;
                best.normal.set(candidate.normal);
                best.point.set(candidate.point);
                bestFriction[0] = friction;
            }
        });
        // a rigid body nearer than the blocks: its own normal, whatever it is, since its faces need not be level
        boolean onABody = world.probeBodies(start, end, sphere ? radius : 0, candidate)
                && (!found[0] || candidate.t < best.t);
        if (onABody) {
            found[0] = true;
            best.t = candidate.t;
            best.normal.set(candidate.normal);
            best.point.set(candidate.point);
            bestFriction[0] = 1;
        }
        if (!found[0]) {
            return;
        }
        out.blockingHit = true;
        out.friction = bestFriction[0];
        out.normal.set(best.normal);
        if (!onABody && maxClimb > 0 && best.normal.y < 1 - 1e-9) {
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
}
