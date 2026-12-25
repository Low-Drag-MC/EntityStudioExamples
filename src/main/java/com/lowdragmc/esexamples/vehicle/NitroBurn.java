package com.lowdragmc.esexamples.vehicle;

/**
 * How high a car's nitro burns from frame to frame, as this client shows it, and when it lights and goes out. The boost
 * itself moves a tick at a time, and on a client that only watches the car, as the server tells it.
 */
final class NitroBurn {

    /** Boost over which it has lit, and under which it is out again. */
    private static final float LIGHTS = 0.12f;

    private static final float GOES_OUT = 0.05f;
    /** Shares of what is left to go it goes in a second. */
    private static final float RISE = 22f;

    private static final float FALL = 13f;

    /** 0 to 1. */
    float level;

    boolean burning;
    /** On the one frame it lights, and on the one it goes out. */
    boolean lit;

    boolean out;
    /** Seconds since it last lit or went out. */
    float since = Float.MAX_VALUE;

    void follow(float boost, float seconds) {
        boolean now = burning ? boost > GOES_OUT : boost > LIGHTS;
        lit = now && !burning;
        out = !now && burning;
        burning = now;
        since = lit || out ? 0f : since + seconds;
        float target = now ? boost : 0f;
        level += (target - level) * (1f - (float) Math.exp(-seconds * (target > level ? RISE : FALL)));
        if (!now && level < 0.01f) {
            level = 0f;
        }
    }

    /** 1 as it lights, gone within {@code seconds}: how far past its steady height it flares up. */
    float flare(float seconds) {
        return burning ? (float) Math.exp(-3f * since / seconds) : 0f;
    }

    void reset() {
        level = 0f;
        burning = false;
        lit = false;
        out = false;
        since = Float.MAX_VALUE;
    }
}
