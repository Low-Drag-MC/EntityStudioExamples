package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/** How well a note was hit. */
public enum Grade {
    PERFECT(0.045f, 100, 0.0085f, 1f),
    GOOD(0.090f, 70, 0.0055f, 0.5f),
    OK(0.135f, 40, 0.0015f, 0f);

    /** How far from its time, either way, in seconds. */
    public final float within;
    public final int points;
    /** What it adds to the crowd's mood. */
    public final float cheers;
    /** What it adds to the great croak. */
    public final float croaks;

    Grade(float within, int points, float cheers, float croaks) {
        this.within = within;
        this.points = points;
        this.cheers = cheers;
        this.croaks = croaks;
    }

    /** The grade of a key that came {@code off} seconds from its note, or null when it did not hit it at all. */
    @Nullable
    public static Grade of(float off) {
        for (Grade grade : values()) {
            if (Math.abs(off) <= grade.within) {
                return grade;
            }
        }
        return null;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
