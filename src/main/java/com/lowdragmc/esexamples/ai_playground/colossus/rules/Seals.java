package com.lowdragmc.esexamples.ai_playground.colossus.rules;

import java.util.Arrays;

/** The seals that hold the giant together: what is left of each, and which can be struck. The last opens after the others. */
public final class Seals {

    public static final float WHOLE = 100f;
    /** What a sword raised all the way does, and one hardly raised. */
    public static final float HARDEST = 34f;

    public static final float LIGHTEST = 6f;

    public enum Struck {
        /** No seal there, or one already broken. */
        NOTHING,
        /** One that does not open yet. */
        SHUT,
        HURT,
        BROKEN
    }

    private final float[] left;

    public Seals(int count) {
        left = new float[count];
        Arrays.fill(left, WHOLE);
    }

    public int count() {
        return left.length;
    }

    public float left(int seal) {
        return left[seal];
    }

    public void left(int seal, float now) {
        left[seal] = now;
    }

    public boolean isBroken(int seal) {
        return left[seal] <= 0f;
    }

    public int broken() {
        int broken = 0;
        for (float each : left) {
            if (each <= 0f) {
                broken++;
            }
        }
        return broken;
    }

    public boolean isOpen(int seal) {
        return !isBroken(seal) && (seal < left.length - 1 || broken() == left.length - 1);
    }

    /** What a plunge of {@code power}, 0 to 1, does to a seal. */
    public static float harm(float power) {
        float p = Math.max(0f, Math.min(1f, power));
        return LIGHTEST + (HARDEST - LIGHTEST) * p * (float) Math.sqrt(p);
    }

    public Struck strike(int seal, float power) {
        if (seal < 0 || seal >= left.length || isBroken(seal)) {
            return Struck.NOTHING;
        }
        if (!isOpen(seal)) {
            return Struck.SHUT;
        }
        left[seal] = Math.max(0f, left[seal] - harm(power));
        return isBroken(seal) ? Struck.BROKEN : Struck.HURT;
    }

    /** The giant gets its breath: what is not broken is whole again. */
    public void heal() {
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0f) {
                left[i] = WHOLE;
            }
        }
    }
}
