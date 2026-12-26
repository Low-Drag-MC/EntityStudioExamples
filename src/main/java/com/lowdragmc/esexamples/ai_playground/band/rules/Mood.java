package com.lowdragmc.esexamples.ai_playground.band.rules;

/** What the crowd makes of the show, from 0, when it has had enough, to 1, when it is beside itself. */
public final class Mood {

    public static final float BEGINS = 0.55f;
    /** Below this one hears them grumble. */
    public static final float GRUMBLES = 0.28f;
    /** Above this they are all on their feet. */
    public static final float RAVES = 0.80f;
    /** Those who are never booed off do not come below this. */
    private static final float PATIENT = 0.12f;

    private Mood() {}

    /**
     * The mood after so many notes.
     *
     * @param players how many play: each is only a part of the band
     */
    public static float after(float mood, Level level, int perfect, int good, int ok, int missed, int strays, int players) {
        float change = perfect * Grade.PERFECT.cheers + good * Grade.GOOD.cheers + ok * Grade.OK.cheers
                - missed * level.missed - strays * level.stray;
        // it falls slower the lower it is, and rises slower the higher
        change *= change > 0f ? 1.25f - 0.75f * mood : 0.55f + 0.75f * mood;
        return Math.clamp(mood + change / Math.max(1, players), level.boos ? 0f : PATIENT, 1f);
    }

    /** Whether they throw tomatoes. */
    public static boolean isOver(float mood, Level level) {
        return level.boos && mood <= 1e-4f;
    }
}
