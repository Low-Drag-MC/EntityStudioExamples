package com.lowdragmc.esexamples.ai_playground.fishing.client;

/**
 * What time of the voyage this client shows. It goes as evenly as the client's own ticks, so far behind the server's that
 * the news of a moment are here when the moment is shown, and it is set right so slowly that nobody sees it.
 */
final class Clock {

    /** How far behind the latest news it stays: they come every other tick. */
    private static final double BEHIND = 2.0;
    private static final double SLOW = 0.04;
    private static final int KEEPS = 40;

    private final double[] early = new double[KEEPS];
    private int heard;
    private long ticks;
    private double off = Double.NaN;
    private double was;

    void hear(int tick) {
        early[heard++ % KEEPS] = tick - ticks;
        if (Double.isNaN(off) || Math.abs(wanted() - off) > 15) {
            off = wanted();
            was = now() - 1;
        }
    }

    private double wanted() {
        double least = Double.MAX_VALUE;
        for (int i = 0; i < Math.min(heard, KEEPS); i++) {
            least = Math.min(least, early[i]);
        }
        return least - BEHIND;
    }

    void tick() {
        was = now();
        ticks++;
        if (!Double.isNaN(off)) {
            off += Math.clamp(wanted() - off, -SLOW, SLOW);
        }
    }

    boolean isSet() {
        return !Double.isNaN(off);
    }

    /** The tick of the voyage that is shown at the end of this tick. */
    double now() {
        return Double.isNaN(off) ? 0 : ticks + off;
    }

    /** In the course of this tick: what is set right is spread over it, so that it never goes back. */
    double at(float partial) {
        return was + (now() - was) * partial;
    }

    void reset() {
        heard = 0;
        off = Double.NaN;
    }
}
