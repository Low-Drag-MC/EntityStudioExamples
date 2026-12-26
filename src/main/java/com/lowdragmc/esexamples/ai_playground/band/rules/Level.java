package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.Locale;

/** How hard a song is made. */
public enum Level {
    /**
     * Here nobody is booed off the stage, and a key too many does no harm.
     */
    EASY(1.75f, 0.010f, 0f, false),
    NORMAL(1.45f, 0.020f, 0.006f, true),
    HARD(1.15f, 0.026f, 0.010f, true);

    /** How long a note is seen before it is due, in seconds. */
    public final float ahead;
    /** What a missed note, and a key pressed for nothing, takes from the crowd's mood. */
    public final float missed;
    public final float stray;
    /** Whether the crowd may have enough. */
    public final boolean boos;

    Level(float ahead, float missed, float stray, boolean boos) {
        this.ahead = ahead;
        this.missed = missed;
        this.stray = stray;
        this.boos = boos;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
