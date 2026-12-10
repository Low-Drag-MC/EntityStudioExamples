package com.lowdragmc.esexamples.vehicle.sim;

/**
 * The solid boxes of the world a wheel can stand on, implemented by the caller (from block collision shapes, or a test
 * floor). The car's own body must not be listed.
 */
@FunctionalInterface
public interface BlockBoxes {

    /**
     * Hands every solid box that overlaps the query box to {@code visitor}, in any order. Boxes are world-space and
     * axis-aligned. Listing a box that does not overlap the query is harmless, only slower.
     */
    void collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, Visitor visitor);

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
