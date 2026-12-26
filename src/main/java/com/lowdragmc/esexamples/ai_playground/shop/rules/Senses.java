package com.lowdragmc.esexamples.ai_playground.shop.rules;

import org.joml.Vector3f;

/** What the owl notices. Angles are radians, lengths blocks. */
public final class Senses {

    /** How far to each side of where its face points it sees. */
    public static final float SIDEWAYS = (float) Math.toRadians(72);
    public static final float SEES = 16f;
    /** How far a head turns from the body: an owl's. */
    public static final float HEAD_TURNS = (float) Math.toRadians(180);

    /** How loud somebody goes. */
    public enum Noise {
        /** Sneaking, or standing. */
        NONE(0f),
        WALK(5.5f),
        /** Running, jumping, striking something. */
        LOUD(10f);

        private final float heard;

        Noise(float heard) {
            this.heard = heard;
        }

        /** Up to how far off. */
        public float heard() {
            return heard;
        }
    }

    private Senses() {}

    /** Whether something {@code to} is before a face at {@code from} that looks along {@code way}: walls are not asked for. */
    public static boolean inSight(Vector3f from, Vector3f way, Vector3f to) {
        Vector3f there = new Vector3f(to).sub(from);
        float far = there.length();
        if (far > SEES) {
            return false;
        }
        // up and down it sees all there is: only the way round counts
        float flat = (float) Math.hypot(there.x, there.z);
        if (flat < 0.4f) {
            return true;
        }
        float along = (float) Math.hypot(way.x, way.z);
        return along > 1e-4f && (there.x * way.x + there.z * way.z) / (flat * along) >= Math.cos(SIDEWAYS);
    }

    public static boolean hears(Noise noise, float distance) {
        return distance < noise.heard();
    }
}
