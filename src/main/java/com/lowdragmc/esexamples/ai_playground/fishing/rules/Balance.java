package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/**
 * The numbers a voyage's length and hardness hang on, all in one place. How one kind of fish differs from another is with
 * {@link Kind}, and how a fight goes with {@link Fight}.
 */
final class Balance {

    /** So many kinds in the album bring the storm. */
    static final int NEEDS = 8;

    /** What the steps of a ware cost, in pearls. */
    static final int[] PRICES = {12, 26, 48};
    /** By the steps bought: what the line bears, how fast the reel is, how much line there is, and how deep a lure goes. */
    static final float[] BEARS = {1f, 1.2f, 1.45f, 1.75f};
    static final float[] REELS = {1.6f, 2f, 2.5f, 3f};
    static final float[] LINES = {22f, 28f, 34f, 40f};
    static final float[] DEPTHS = {5f, 8f, 11f, 13.5f};

    /** The weather: ticks of calm, and of rain. */
    static final int CALM = 2200;
    static final int RAINS = 1500;

    /**
     * By how many fish together: how readily a lure is taken, and how fast the Old One tires. Four fill an album far sooner
     * than one does, and their voyage is to be neither a rush nor that of one alone a toil.
     */
    private static final float[] EAGER = {1.6f, 1.6f, 1.2f, 0.9f, 0.6f};
    private static final float[] TIRES = {1.2f, 1.2f, 1f, 0.9f, 0.8f};

    /** One of a kind that got away and is not in the album yet: the next of it is so much less fresh, and by no more than this. */
    private static final float WEARIER = 0.14f;
    private static final float WEARIEST = 0.45f;

    private Balance() {}

    /** How fresh one is at the hook of whose kind so many got away. */
    static float fresh(int escaped) {
        return 1f - Math.min(WEARIEST, WEARIER * escaped);
    }

    static float eager(int crew) {
        return EAGER[Math.clamp(crew, 0, EAGER.length - 1)];
    }

    static float tires(int crew) {
        return TIRES[Math.clamp(crew, 0, TIRES.length - 1)];
    }
}
