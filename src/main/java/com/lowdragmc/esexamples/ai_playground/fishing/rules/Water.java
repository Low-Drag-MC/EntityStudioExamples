package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import java.util.List;

/**
 * The bottle's water: how high it stands at a place and a time, a sum of a few waves. Everything that floats asks this, on
 * the server and on every client, and the water's shader is told the same waves ({@link #WAVES}).
 */
public final class Water {

    /**
     * One wave that runs along (kx, kz), radians a block, and goes on by {@code turns} radians a second. {@code calm} and
     * {@code storm} are how high it is in the one and the other.
     */
    public record Wave(float kx, float kz, float turns, float from, float calm, float storm) {

        /** @param long_ from crest to crest, blocks; @param way where it runs, degrees from the bottle's axis */
        static Wave of(double long_, double way, double from, double calm, double storm) {
            double k = 2 * Math.PI / long_;
            double a = Math.toRadians(way);
            // waves on deep water: the longer the faster
            return new Wave((float) (k * Math.sin(a)), (float) (k * Math.cos(a)), (float) Math.sqrt(9.8 * k), (float) from, (float) calm, (float) storm);
        }

        public float high(float weather) {
            return calm + (storm - calm) * weather;
        }

        /** Where in its round it is at the bottle's middle, 0 to 2 pi. Kept small: a shader's numbers are short. */
        public float phase(double seconds) {
            double turn = turns * seconds + from;
            return (float) (turn - 2 * Math.PI * Math.floor(turn / (2 * Math.PI)));
        }
    }

    /** What the shader has room for as well. */
    public static final List<Wave> WAVES = List.of(
            Wave.of(19.0, 168, 0.3, 0.022, 0.40),
            Wave.of(12.5, 201, 1.9, 0.026, 0.25),
            Wave.of(8.3, 148, 4.1, 0.024, 0.14),
            Wave.of(5.7, 232, 2.6, 0.016, 0.06),
            Wave.of(4.1, 118, 5.5, 0.010, 0.03));

    private Water() {}

    public static double seconds(double tick) {
        return tick / 20.0;
    }

    /** @param weather 0 calm, 1 storm */
    public static float high(double x, double z, double tick, float weather) {
        double seconds = seconds(tick);
        double sum = 0;
        for (Wave wave : WAVES) {
            sum += wave.high(weather) * Math.sin(wave.kx * x + wave.kz * z - wave.phase(seconds));
        }
        return (float) sum;
    }

    /** The most it can stand over calm water. */
    public static float highest(float weather) {
        float sum = 0f;
        for (Wave wave : WAVES) {
            sum += wave.high(weather);
        }
        return sum;
    }
}
