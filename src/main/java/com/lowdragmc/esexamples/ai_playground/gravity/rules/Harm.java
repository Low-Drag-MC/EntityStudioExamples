package com.lowdragmc.esexamples.ai_playground.gravity.rules;

/** What falling, being fallen on and bursts do. Speeds are in blocks/s, distances in blocks. */
public final class Harm {

    /** How hard everything is pulled to the side that is down, blocks/s². */
    public static final float GRAVITY = 32f;

    /** A walker lands on its feet up to this speed: a fall of three blocks. */
    public static final float SAFE_LANDING = 14f;
    /** A drone has no feet to land on. */
    public static final float SAFE_CRASH = 8f;
    /** What moves slower than this only pushes. */
    public static final float SAFE_KNOCK = 7f;
    /** A barrel somebody threw goes off when it hits something this fast. One that only fell with the room does not. */
    public static final float BARREL_BREAKS = 10f;
    public static final float BARREL_DAMAGE = 90f;

    /** How fast the General has to land to crack: a fall of seven blocks. */
    public static final float CRACKS_AT = 21f;

    private Harm() {}

    /** What made the harm: a kill by {@link #GRAVITY} counts for more. */
    public enum Cause {
        SHOT(false),
        BURST(false),
        /** Fell too far. */
        FALL(true),
        /** Something fell or was thrown onto it, or a barrel burst that did. */
        CRUSHED(true);

        private final boolean gravity;

        Cause(boolean gravity) {
            this.gravity = gravity;
        }

        public boolean isGravity() {
            return gravity;
        }
    }

    /**
     * For landing at {@code speed}. From the floor to the ceiling is about 29 blocks/s and most of a walker's health; the
     * length of the room is 40 and all of it.
     */
    public static float landing(FoeKind kind, float speed) {
        return switch (kind) {
            case WALKER -> Math.max(0f, speed - SAFE_LANDING) * 3f;
            case DRONE -> Math.max(0f, speed - SAFE_CRASH) * 3f;
            case GENERAL -> speed < CRACKS_AT ? 0f : 1f;
        };
    }

    /** For being hit by a loose thing at {@code speed}, the one measured against the other. Seven blocks up kills a walker. */
    public static float knock(float speed) {
        return Math.min(150f, Math.max(0f, speed - SAFE_KNOCK) * 6f);
    }

    /** For a burst of {@code full} at {@code distance}: all of it within a block, a quarter at {@code radius}, none past it. */
    public static float burst(float distance, float radius, float full) {
        if (distance > radius) {
            return 0f;
        }
        float out = Math.max(0f, distance - 1f) / Math.max(0.01f, radius - 1f);
        return full * (1f - 0.75f * out);
    }
}
