package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Exact segment and moving-sphere tests against axis-aligned boxes.
 *
 * @implNote The sphere test is Ericson, Real-Time Collision Detection, section 5.5.7: intersect the segment with the
 *     box grown by the radius, then, depending on which region of the box the entry point lies outside of, accept the
 *     face hit or intersect the capsule of the edge (two edges' worth at a corner) it entered by. The segment test is
 *     the slab test of section 5.3.3.
 */
public final class SweepMath {

    public static final int MISS = 0;
    public static final int HIT = 1;
    /** The sphere already overlaps the box, or the ray starts strictly inside it, at the start of the sweep. */
    public static final int START_OVERLAP = 2;

    private static final double PARALLEL_EPSILON = 1e-12;

    private SweepMath() {}

    /** Where a sweep or ray first touched a box. */
    public static final class Hit {
        /** Fraction of the way from start to end, 0..1. */
        public double t;
        /** The box's outward normal at the contact, unit length. */
        public final Vector3d normal = new Vector3d();
        /** The point on the box touched. */
        public final Vector3d point = new Vector3d();
    }

    /**
     * Sweeps a sphere of radius {@code r} with its centre from {@code start} to {@code end} against the box.
     *
     * @return {@link #HIT} with {@code out} filled, {@link #MISS}, or {@link #START_OVERLAP} when the sphere already
     *     overlaps the box at {@code start} (touching counts as a hit at t = 0, not an overlap)
     */
    public static int sweepSphere(Vector3dc start, Vector3dc end, double r, double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ, Hit out) {
        double cx = Math.max(minX, Math.min(maxX, start.x())) - start.x();
        double cy = Math.max(minY, Math.min(maxY, start.y())) - start.y();
        double cz = Math.max(minZ, Math.min(maxZ, start.z())) - start.z();
        if (cx * cx + cy * cy + cz * cz < r * r) {
            return START_OVERLAP;
        }
        double[] tEnter = new double[1];
        int axis = segmentBox(start, end, minX - r, minY - r, minZ - r, maxX + r, maxY + r, maxZ + r, tEnter);
        if (axis == NO_ENTRY) {
            return MISS;
        }
        double t = tEnter[0];
        double px = start.x() + (end.x() - start.x()) * t;
        double py = start.y() + (end.y() - start.y()) * t;
        double pz = start.z() + (end.z() - start.z()) * t;
        int u = 0;
        int v = 0;
        if (px < minX) u |= 1;
        if (px > maxX) v |= 1;
        if (py < minY) u |= 2;
        if (py > maxY) v |= 2;
        if (pz < minZ) u |= 4;
        if (pz > maxZ) v |= 4;
        int m = u + v;
        double[] box = {minX, minY, minZ, maxX, maxY, maxZ};
        if (m == 7) {
            double best = Double.MAX_VALUE;
            Vector3d corner = corner(box, v);
            for (int bit = 1; bit <= 4; bit <<= 1) {
                double tc = segmentCapsule(start, end, corner, corner(box, v ^ bit), r);
                if (tc >= 0 && tc < best) {
                    best = tc;
                }
            }
            if (best == Double.MAX_VALUE) {
                return MISS;
            }
            t = best;
        } else if ((m & (m - 1)) != 0) {
            double tc = segmentCapsule(start, end, corner(box, u ^ 7), corner(box, v), r);
            if (tc < 0) {
                return MISS;
            }
            t = tc;
        }
        out.t = t;
        Vector3d centre = new Vector3d(start).lerp(end, t);
        out.point.set(
                Math.max(minX, Math.min(maxX, centre.x)),
                Math.max(minY, Math.min(maxY, centre.y)),
                Math.max(minZ, Math.min(maxZ, centre.z)));
        out.normal.set(centre).sub(out.point);
        double len = out.normal.length();
        if (len > PARALLEL_EPSILON) {
            out.normal.div(len);
        } else {
            out.normal.set(start).sub(end).normalize();
        }
        return HIT;
    }

    /**
     * Intersects the segment from {@code start} to {@code end} with the box.
     *
     * @return {@link #HIT} with {@code out} filled, {@link #MISS}, or {@link #START_OVERLAP} when {@code start} is
     *     strictly inside the box (on its surface and moving in counts as a hit at t = 0)
     */
    public static int raycast(Vector3dc start, Vector3dc end, double minX, double minY, double minZ, double maxX,
            double maxY, double maxZ, Hit out) {
        if (start.x() > minX && start.x() < maxX && start.y() > minY && start.y() < maxY && start.z() > minZ
                && start.z() < maxZ) {
            return START_OVERLAP;
        }
        double[] tEnter = new double[1];
        int axis = segmentBox(start, end, minX, minY, minZ, maxX, maxY, maxZ, tEnter);
        if (axis < 0) {
            return MISS;
        }
        out.t = tEnter[0];
        out.point.set(start).lerp(end, out.t);
        double d = axis == 0 ? end.x() - start.x() : axis == 1 ? end.y() - start.y() : end.z() - start.z();
        out.normal.zero().setComponent(axis, d > 0 ? -1 : 1);
        return HIT;
    }

    private static final int NO_ENTRY = -2;
    /** {@link #segmentBox} result when the segment starts inside the box: it never crosses a face going in. */
    private static final int STARTS_INSIDE = -1;

    /**
     * Slab test of the segment against a box. Returns the axis whose face the segment enters through (0, 1, 2) with
     * the entry fraction in {@code tOut[0]}, {@link #STARTS_INSIDE} with 0 when it starts inside, or {@link #NO_ENTRY}.
     */
    private static int segmentBox(Vector3dc start, Vector3dc end, double minX, double minY, double minZ, double maxX,
            double maxY, double maxZ, double[] tOut) {
        double tMin = 0;
        double tMax = 1;
        int enterAxis = STARTS_INSIDE;
        double[] o = {start.x(), start.y(), start.z()};
        double[] d = {end.x() - start.x(), end.y() - start.y(), end.z() - start.z()};
        double[] lo = {minX, minY, minZ};
        double[] hi = {maxX, maxY, maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < PARALLEL_EPSILON) {
                if (o[i] < lo[i] || o[i] > hi[i]) {
                    return NO_ENTRY;
                }
            } else {
                double ood = 1.0 / d[i];
                double t1 = (lo[i] - o[i]) * ood;
                double t2 = (hi[i] - o[i]) * ood;
                if (t1 > t2) {
                    double tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                // ">=" so a start lying on the face it moves through counts as entering at t = 0
                if (t1 >= tMin) {
                    tMin = t1;
                    enterAxis = i;
                }
                tMax = Math.min(tMax, t2);
                if (tMin > tMax) {
                    return NO_ENTRY;
                }
            }
        }
        tOut[0] = tMin;
        return enterAxis;
    }

    private static Vector3d corner(double[] box, int n) {
        return new Vector3d(
                (n & 1) != 0 ? box[3] : box[0],
                (n & 2) != 0 ? box[4] : box[1],
                (n & 4) != 0 ? box[5] : box[2]);
    }

    /**
     * Earliest fraction along the segment where it touches the capsule from {@code p} to {@code q} of radius
     * {@code r}, or -1. The segment must start outside the capsule.
     */
    static double segmentCapsule(Vector3dc a, Vector3dc b, Vector3dc p, Vector3dc q, double r) {
        double best = -1;
        Vector3d d = new Vector3d(b).sub(a);
        Vector3d axis = new Vector3d(q).sub(p);
        double len = axis.length();
        if (len > PARALLEL_EPSILON) {
            axis.div(len);
            Vector3d m = new Vector3d(a).sub(p);
            Vector3d mPerp = new Vector3d(m).fma(-m.dot(axis), axis);
            Vector3d dPerp = new Vector3d(d).fma(-d.dot(axis), axis);
            double qa = dPerp.lengthSquared();
            if (qa > PARALLEL_EPSILON) {
                double qb = 2 * mPerp.dot(dPerp);
                double qc = mPerp.lengthSquared() - r * r;
                double disc = qb * qb - 4 * qa * qc;
                if (disc >= 0) {
                    double t = (-qb - Math.sqrt(disc)) / (2 * qa);
                    if (t >= 0 && t <= 1) {
                        double along = m.dot(axis) + t * d.dot(axis);
                        if (along >= 0 && along <= len) {
                            best = t;
                        }
                    }
                }
            }
        }
        best = earliest(best, segmentSphere(a, d, p, r));
        best = earliest(best, segmentSphere(a, d, q, r));
        return best;
    }

    private static double earliest(double a, double b) {
        if (a < 0) {
            return b;
        }
        if (b < 0) {
            return a;
        }
        return Math.min(a, b);
    }

    private static double segmentSphere(Vector3dc a, Vector3dc d, Vector3dc centre, double r) {
        double mx = a.x() - centre.x();
        double my = a.y() - centre.y();
        double mz = a.z() - centre.z();
        double qa = d.lengthSquared();
        if (qa < PARALLEL_EPSILON) {
            return -1;
        }
        double qb = 2 * (mx * d.x() + my * d.y() + mz * d.z());
        double qc = mx * mx + my * my + mz * mz - r * r;
        double disc = qb * qb - 4 * qa * qc;
        if (disc < 0) {
            return -1;
        }
        double t = (-qb - Math.sqrt(disc)) / (2 * qa);
        return t >= 0 && t <= 1 ? t : -1;
    }
}
