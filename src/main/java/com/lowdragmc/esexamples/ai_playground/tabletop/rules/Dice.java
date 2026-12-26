package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** Chance that comes out the same from the same seed, on every machine. */
final class Dice {

    private long state;

    Dice(long seed) {
        state = seed * 0x9E3779B97F4A7C15L + 0x2545F4914F6CDD1DL;
    }

    private int bits() {
        state ^= state << 13;
        state ^= state >>> 7;
        state ^= state << 17;
        return (int) (state >>> 33);
    }

    int below(int bound) {
        return (bits() & Integer.MAX_VALUE) % bound;
    }

    /** From 0 to 1. */
    float share() {
        return below(1 << 20) / (float) (1 << 20);
    }
}
