package com.lowdragmc.esexamples.vehicle.sim;

import org.joml.Vector3dc;

/**
 * The solid boxes of the world a wheel can stand on, implemented by the caller (from block collision shapes, or a test
 * floor), and whatever else solid it may meet. The car's own body must not be listed.
 */
@FunctionalInterface
public interface BlockBoxes {

    /**
     * Hands every solid box that overlaps the query box to {@code visitor}, in any order. Boxes are world-space and
     * axis-aligned. Listing a box that does not overlap the query is harmless, only slower.
     */
    void collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, Visitor visitor);

    /**
     * The first of whatever else is solid (a rigid body) that a wheel's probe meets, besides the boxes: a ball of
     * {@code radius} swept from {@code start} to {@code end}, or a ray when it is 0. What the probe starts inside is not
     * met, as with the boxes, nor is a face steeper than {@link WheelProbe#SLOPE} met before the probe has gone
     * {@code sides}, which is a wall. Its surface is ordinary ground to the tyre. None by default.
     *
     * @return whether one was met, into {@code out}
     */
    default boolean probeBodies(Vector3dc start, Vector3dc end, double radius, double sides, SweepMath.Hit out) {
        return false;
    }

    /** Receives the boxes {@link #collect} finds. */
    @FunctionalInterface
    interface Visitor {

        /**
         * One box and the friction of its surface; 1 keeps the tyre's own tuning unchanged, lower is more slippery.
         */
        void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double friction);

        /** One box with the neutral friction 1. */
        default void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            box(minX, minY, minZ, maxX, maxY, maxZ, 1.0);
        }
    }
}
