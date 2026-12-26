package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/** What a fish does at the line. */
public enum Manner {
    /** Straight away from the rod. */
    RUN(1f, 0f, -0.10f),
    /** Off to one side: the rod is leant to the other. */
    SIDE(0.38f, 1f, 0f),
    DIVE(0.45f, 0.25f, -1f),
    /** Up and out of the water: one lets it have line, or it shakes the hook out. */
    JUMP(0.55f, 0.35f, 1f),
    /** Lies at the bottom and is heavy. */
    SULK(0.45f, 0.45f, -0.8f),
    /** Round the nearest rock, or the wreck. */
    ROUND(0.6f, 0.6f, -0.3f),
    /** In pulls, one after the other. */
    JERK(0.85f, 0.35f, -0.25f),
    /** Goes and stops, as if it were being counted. */
    BEAT(0.7f, 0.7f, 0f),
    /** Towards the rod: the line goes slack. */
    COME(-1f, 0.2f, 0.1f),
    /** Gets its breath back. */
    REST(0.2f, 0.2f, 0f);

    /** Which way it goes: from the rod, to the side, and up. */
    final float out;
    final float side;
    final float up;

    Manner(float out, float side, float up) {
        this.out = out;
        this.side = side;
        this.up = up;
    }

    /** A manner of a kind: how often, for how long, and how hard it pulls meanwhile. */
    record Habit(Manner manner, float weight, float least, float most, float effort) {}

    static Habit habit(Manner manner, double weight, double least, double most, double effort) {
        return new Habit(manner, (float) weight, (float) least, (float) most, (float) effort);
    }
}
