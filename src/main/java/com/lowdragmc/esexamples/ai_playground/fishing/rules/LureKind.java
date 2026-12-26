package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/** What hangs on the line. */
public enum LureKind {
    /** Glows: for those of the deep. */
    BEAD(1.0f),
    /** Glitters as it moves: for the quick ones. */
    SPOON(1.5f),
    /** Smells: for the shy ones. */
    CRUMB(0.8f);

    /** How fast it sinks, blocks a second. */
    public final float sinks;

    LureKind(float sinks) {
        this.sinks = sinks * 2.2f;
    }

    public static LureKind at(int index) {
        return values()[Math.floorMod(index, values().length)];
    }
}
