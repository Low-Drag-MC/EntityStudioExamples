package com.lowdragmc.esexamples.ai_playground.band.rules;

/**
 * One note of a chart.
 *
 * @param at when it is due, in seconds of the song
 * @param lane which of the four strings it comes down
 * @param hold for how long its key is kept down after that, or 0
 */
public record Note(float at, int lane, float hold, Part part) {

    public static final int LANES = 4;

    public boolean isHeld() {
        return hold > 0f;
    }

    public float end() {
        return at + hold;
    }
}
