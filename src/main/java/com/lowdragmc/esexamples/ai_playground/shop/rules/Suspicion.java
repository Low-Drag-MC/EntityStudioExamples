package com.lowdragmc.esexamples.ai_playground.shop.rules;

/** How sure the owl is that a customer is up to something: from 0 to 1, where it gives the alarm. */
public final class Suspicion {

    /** What it sees them do. */
    public enum Seen {
        NOTHING(-0.25f),
        /** Creeping about in a shop. */
        SNEAKING(0.10f),
        /** A hand on the goods. */
        REACHING(1.6f),
        /** Something under the arm that is not paid for. */
        CARRYING(2.4f);

        private final float aSecond;

        Seen(float aSecond) {
            this.aSecond = aSecond;
        }
    }

    /** Creeping alone is no crime: it only makes the owl look. */
    private static final float SNEAKING_TO = 0.45f;

    private float level;

    /** Returns whether it is sure now. */
    public boolean see(Seen seen, float seconds) {
        float next = level + seen.aSecond * seconds;
        if (seen == Seen.SNEAKING) {
            next = level > SNEAKING_TO ? level : Math.min(next, SNEAKING_TO);
        }
        level = Math.clamp(next, 0f, 1f);
        return level >= 1f;
    }

    public float level() {
        return level;
    }

    public void forget() {
        level = 0f;
    }
}
