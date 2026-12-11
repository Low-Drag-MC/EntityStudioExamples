package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.sweep.BoxCast;
import com.lowdragmc.entitystudio.core.movement.sweep.BoxList;
import com.lowdragmc.entitystudio.core.movement.sweep.ObstacleSource;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedBox;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedMover;
import com.lowdragmc.entitystudio.core.movement.sweep.SweepHit;
import java.util.Arrays;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The car's colliders moved together through the world without the physics, as boxes ({@link VehicleBody.Boxes}): the
 * first any of them touches stops them all, what is left of the move slides along it, and a box that starts inside
 * something is first pushed out of it. What {@link OrientedMover} does for one box, for several.
 *
 * <p>Relative to wherever the caller measures from, as the world's boxes are.
 *
 * @implNote Unreal sweeps a primitive of several shapes as one: the first hit of any of them
 *     ({@code UPrimitiveComponent::MoveComponent}), and Mover's {@code TrySafeMoveUpdatedComponent} and its slide
 *     with the two-wall adjustment are the same for it as for a capsule. Their margins here are
 *     {@link OrientedMover}'s. No step up: a car climbs on its wheels.
 */
final class VehicleSweep {

    /** Unreal's {@code ComputePenetrationAdjustment} margin, 0.125 cm, in blocks. */
    private static final double PENETRATION_MARGIN = 0.00125;
    /** Unreal's overlap-test inflation in {@code TryMoveToResolvePenetration}, 0.1 cm. */
    private static final double PENETRATION_INFLATION = 0.001;
    /** Unreal's {@code SMALL_MOVE_DISTANCE}, 1e-3 cm: a slide shorter than this is not worth a sweep. */
    private static final double SMALL_MOVE = 1.0E-5;
    /** Unreal's two-wall nudge, 0.01 cm, off the same wall hit twice. */
    private static final double SAME_WALL_NUDGE = 1.0E-4;

    private OrientedBox[] boxes = new OrientedBox[0];
    private int count;

    /** What the last {@link #move} moved them by. */
    double mx;

    double my;
    double mz;

    private final OrientedBox probe = new OrientedBox();
    private final SweepHit hit = new SweepHit();
    private final SweepHit test = new SweepHit();
    private final SweepHit each = new SweepHit();
    private final double[] slide = new double[3];
    private final double[] firstNormal = new double[3];
    private final Quaterniond turn = new Quaterniond();
    private final Vector3d axis = new Vector3d();

    /** Puts the boxes of {@code shape} on a car whose origin is at {@code (x, y, z)}, turned by {@code rotation}. */
    VehicleSweep place(VehicleBody.Boxes shape, double x, double y, double z, Quaterniond rotation) {
        if (boxes.length < shape.count) {
            int was = boxes.length;
            boxes = Arrays.copyOf(boxes, shape.count);
            for (int i = was; i < shape.count; i++) {
                boxes[i] = new OrientedBox();
            }
        }
        count = shape.count;
        for (int i = 0; i < count; i++) {
            OrientedBox box = boxes[i];
            rotation.mul(shape.turn[i], turn);
            for (int k = 0; k < 3; k++) {
                turn.transform(axis.set(k == 0 ? 1 : 0, k == 1 ? 1 : 0, k == 2 ? 1 : 0));
                box.axes[k * 3] = axis.x;
                box.axes[k * 3 + 1] = axis.y;
                box.axes[k * 3 + 2] = axis.z;
            }
            box.e0 = shape.half[i].x;
            box.e1 = shape.half[i].y;
            box.e2 = shape.half[i].z;
            rotation.transform(shape.centre[i], axis);
            box.x = x + axis.x;
            box.y = y + axis.y;
            box.z = z + axis.z;
        }
        return this;
    }

    /** How deep the boxes as placed are in what they touch, the deepest of them; 0 when all are free. */
    double penetration(BoxList world) {
        double deepest = 0.0;
        for (int i = 0; i < count; i++) {
            if (world.sweep(boxes[i], 0.0, 0.0, 0.0, each) && each.startPenetrating) {
                deepest = Math.max(deepest, each.depth);
            }
        }
        return deepest;
    }

    /** Moves the boxes as placed by {@code (dx, dy, dz)} through {@code world}: {@link #mx} and the rest say how far. */
    void move(BoxList world, double dx, double dy, double dz) {
        mx = my = mz = 0.0;
        if (count == 0) {
            offset(dx, dy, dz);
            return;
        }
        if (!safeMove(world, dx, dy, dz)) {
            return;
        }
        planeProject(dx, dy, dz, hit, 1.0 - hit.time, slide);
        if (slide[0] * dx + slide[1] * dy + slide[2] * dz <= 0.0 || nearlyZero(slide)) {
            return;
        }
        firstNormal[0] = hit.nx;
        firstNormal[1] = hit.ny;
        firstNormal[2] = hit.nz;
        double slideX = slide[0];
        double slideY = slide[1];
        double slideZ = slide[2];
        if (!safeMove(world, slideX, slideY, slideZ)) {
            return;
        }
        twoWall(slideX, slideY, slideZ, hit, firstNormal, dx, dy, dz, slide);
        if (nearlyZero(slide) || slide[0] * dx + slide[1] * dy + slide[2] * dz <= 0.0) {
            return;
        }
        safeMove(world, slide[0], slide[1], slide[2]);
    }

    private void offset(double dx, double dy, double dz) {
        for (int i = 0; i < count; i++) {
            boxes[i].offset(dx, dy, dz);
        }
        mx += dx;
        my += dy;
        mz += dz;
    }

    /** The first any box touches sweeping by {@code (dx, dy, dz)}: one started inside first, the deepest of those. */
    private boolean sweep(BoxList world, double dx, double dy, double dz, SweepHit out) {
        boolean touched = false;
        for (int i = 0; i < count; i++) {
            if (world.sweep(boxes[i], dx, dy, dz, each) && (!touched || earlier(each, out))) {
                out.set(each);
                touched = true;
            }
        }
        return touched;
    }

    private static boolean earlier(SweepHit a, SweepHit b) {
        if (a.startPenetrating != b.startPenetrating) {
            return a.startPenetrating;
        }
        if (a.startPenetrating) {
            return a.depth > b.depth;
        }
        return a.time < b.time;
    }

    /**
     * Unreal's {@code TrySafeMoveUpdatedComponent}: sweep; out of what a box starts inside, then the move once more.
     *
     * @return whether something stopped it, {@link #hit} saying what
     */
    private boolean safeMove(BoxList world, double dx, double dy, double dz) {
        hit.reset();
        if (!sweep(world, dx, dy, dz, hit)) {
            offset(dx, dy, dz);
            return false;
        }
        if (hit.startPenetrating) {
            if (!resolvePenetration(world)) {
                return true; // stuck: stays where it is, and says so
            }
            hit.reset();
            if (!sweep(world, dx, dy, dz, hit)) {
                offset(dx, dy, dz);
                return false;
            }
            if (hit.startPenetrating) {
                return true;
            }
        }
        offset(dx * hit.time, dy * hit.time, dz * hit.time);
        return true;
    }

    /** Out of what {@link #hit} started inside, along its least way out, if that takes every box clear. */
    private boolean resolvePenetration(BoxList world) {
        double distance = Math.max(hit.depth, 0.0) + PENETRATION_MARGIN;
        double ax = hit.nx * distance;
        double ay = hit.ny * distance;
        double az = hit.nz * distance;
        boolean clear = true;
        for (int i = 0; i < count && clear; i++) {
            OrientedBox moved = probe.set(boxes[i]).offset(ax, ay, az);
            moved.e0 += PENETRATION_INFLATION;
            moved.e1 += PENETRATION_INFLATION;
            moved.e2 += PENETRATION_INFLATION;
            clear = !world.sweep(moved, 0.0, 0.0, 0.0, test);
        }
        if (clear) {
            offset(ax, ay, az);
            return true;
        }
        // not clear: sweep there, and let what the boxes are moving out of go
        if (!sweepIgnoringExits(world, ax, ay, az, test)) {
            offset(ax, ay, az);
            return true;
        }
        if (test.startPenetrating) {
            return false;
        }
        offset(ax * test.time, ay * test.time, az * test.time);
        return test.time > 0.0;
    }

    /** A sweep that does not count what a box starts inside when the move takes it out of that. */
    private boolean sweepIgnoringExits(BoxList world, double dx, double dy, double dz, SweepHit out) {
        out.reset();
        boolean touched = false;
        ObstacleSource extra = world.extra();
        for (int b = 0; b < count; b++) {
            OrientedBox box = boxes[b];
            for (int i = 0; i < world.size(); i++) {
                if (BoxCast.cast(box, dx, dy, dz, world.minX(i), world.minY(i), world.minZ(i), world.maxX(i),
                                world.maxY(i), world.maxZ(i), each)
                        && !(each.startPenetrating && each.nx * dx + each.ny * dy + each.nz * dz > 0.0)
                        && (!touched || each.startPenetrating || (!out.startPenetrating && each.time < out.time))) {
                    out.set(each);
                    touched = true;
                }
            }
            if (extra != null
                    && extra.sweep(box, dx, dy, dz, true, each)
                    && (!touched || each.startPenetrating || (!out.startPenetrating && each.time < out.time))) {
                out.set(each);
                touched = true;
            }
        }
        return touched;
    }

    private static void planeProject(double dx, double dy, double dz, SweepHit hit, double fraction, double[] out) {
        double along = dx * hit.nx + dy * hit.ny + dz * hit.nz;
        out[0] = (dx - hit.nx * along) * fraction;
        out[1] = (dy - hit.ny * along) * fraction;
        out[2] = (dz - hit.nz * along) * fraction;
    }

    /** Unreal's {@code ComputeTwoWallAdjustedDelta}, as {@link OrientedMover} has it. */
    private static void twoWall(double dx, double dy, double dz, SweepHit hit, double[] oldNormal, double desiredX,
            double desiredY, double desiredZ, double[] out) {
        double remaining = 1.0 - hit.time;
        double dot = oldNormal[0] * hit.nx + oldNormal[1] * hit.ny + oldNormal[2] * hit.nz;
        if (dot <= 0.0) {
            // a crease of ninety degrees or less: along it
            double cx = hit.ny * oldNormal[2] - hit.nz * oldNormal[1];
            double cy = hit.nz * oldNormal[0] - hit.nx * oldNormal[2];
            double cz = hit.nx * oldNormal[1] - hit.ny * oldNormal[0];
            double length = Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (length < 1.0E-9) {
                out[0] = out[1] = out[2] = 0.0;
                return;
            }
            cx /= length;
            cy /= length;
            cz /= length;
            double along = (dx * cx + dy * cy + dz * cz) * remaining;
            out[0] = cx * along;
            out[1] = cy * along;
            out[2] = cz * along;
            return;
        }
        planeProject(dx, dy, dz, hit, remaining, out);
        if (out[0] * desiredX + out[1] * desiredY + out[2] * desiredZ <= 0.0) {
            out[0] = out[1] = out[2] = 0.0;
        } else if (Math.abs(dot - 1.0) < 1.0E-4) {
            // the same wall again: off it a hair, or it is hit forever
            out[0] += hit.nx * SAME_WALL_NUDGE;
            out[1] += hit.ny * SAME_WALL_NUDGE;
            out[2] += hit.nz * SAME_WALL_NUDGE;
        }
    }

    private static boolean nearlyZero(double[] v) {
        return Math.abs(v[0]) <= SMALL_MOVE && Math.abs(v[1]) <= SMALL_MOVE && Math.abs(v[2]) <= SMALL_MOVE;
    }
}
