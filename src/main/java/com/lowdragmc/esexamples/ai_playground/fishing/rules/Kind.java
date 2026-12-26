package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import static com.lowdragmc.esexamples.ai_playground.fishing.rules.Manner.habit;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Manner.Habit;
import java.util.List;

/** The twelve who live in the bottle: where, how shy, what they fancy, and how they fight. */
public enum Kind {
    BOATFISH(new Body(0.35f, 0.22f, 1), new Home(2, 7, 0.4f, 2.0f, 1.1f, 3.2f), new Taste(0.5f, 0.4f, 1.0f, 0.10f, 22, 2),
            new Might(0.92f, 0.056f, 2.4f, 2.6f),
            habit(Manner.SIDE, 4, 0.8, 1.5, 0.9), habit(Manner.RUN, 2, 0.6, 1.1, 0.9), habit(Manner.REST, 3, 0.8, 1.4, 0.3)),
    BREAM(new Body(0.30f, 0.45f, 2), new Home(2, 6, 1.6f, 5.5f, 1.0f, 2.8f), new Taste(0.7f, 0.6f, 0.9f, 0.15f, 20, 2),
            new Might(0.98f, 0.050f, 2.2f, 2.6f),
            habit(Manner.SIDE, 3, 0.9, 1.6, 0.9), habit(Manner.DIVE, 3, 0.7, 1.3, 0.9), habit(Manner.REST, 3, 0.8, 1.4, 0.3)),
    CRAB(new Body(0.40f, 1.6f, 4), new Home(4, 1, -1f, -1f, 0.35f, 1.6f), new Taste(0.3f, 0.2f, 1.0f, 0.05f, 26, 3),
            new Might(1.00f, 0.044f, 0.7f, 4.0f),
            habit(Manner.SULK, 5, 1.6, 2.8, 0.95), habit(Manner.REST, 3, 1.0, 1.8, 0.35)),
    EEL(new Body(1.10f, 2.1f, 7), new Home(2, 1, -2f, -2f, 1.5f, 2.2f), new Taste(0.9f, 0.3f, 0.6f, 0.30f, 17, 1),
            new Might(1.12f, 0.034f, 2.6f, 2.2f),
            habit(Manner.ROUND, 4, 1.6, 2.6, 0.95), habit(Manner.SIDE, 3, 0.7, 1.1, 1.0), habit(Manner.REST, 3, 0.8, 1.4, 0.3)),
    PUFFER(new Body(0.45f, 1.2f, 8), new Home(4, 1, 8.0f, 12.0f, 0.7f, 1.9f), new Taste(1.0f, 0.1f, 0.3f, 0.10f, 22, 2),
            new Might(1.23f, 0.032f, 1.5f, 3.0f),
            habit(Manner.DIVE, 3, 1.0, 1.6, 0.95), habit(Manner.SULK, 3, 1.0, 1.8, 0.9), habit(Manner.REST, 3, 1.0, 1.6, 0.25)),
    TROUT(new Body(0.70f, 1.8f, 5), new Home(5, 1, 1.0f, 4.5f, 2.0f, 5.0f), new Taste(0.2f, 1.0f, 0.4f, 0.25f, 15, 1),
            new Might(1.00f, 0.042f, 4.0f, 2.0f),
            habit(Manner.JUMP, 3, 1.3, 1.3, 1.0), habit(Manner.RUN, 3, 0.8, 1.4, 1.0), habit(Manner.SIDE, 3, 0.6, 1.1, 0.95),
            habit(Manner.REST, 3, 0.7, 1.2, 0.3)),
    PIKE(new Body(0.90f, 3.4f, 9), new Home(3, 1, 2.5f, 7.5f, 1.8f, 4.6f), new Taste(0.3f, 0.9f, 0.2f, 0.10f, 14, 1),
            new Might(1.33f, 0.032f, 3.6f, 2.0f),
            habit(Manner.BEAT, 5, 2.4, 3.6, 1.0), habit(Manner.RUN, 2, 0.6, 1.0, 1.0), habit(Manner.REST, 2, 0.8, 1.2, 0.3)),
    JELLY(new Body(0.80f, 1.0f, 9), new Home(5, 1, 1.0f, 5.0f, 0.5f, 1.2f), new Taste(0.9f, 0.3f, 0.5f, 0.05f, 24, 3),
            new Might(1.08f, 0.038f, 1.1f, 2.4f),
            habit(Manner.JERK, 4, 1.6, 2.6, 0.9), habit(Manner.COME, 2, 0.6, 1.0, 0.5), habit(Manner.REST, 3, 1.0, 1.6, 0.25)),
    RAY(new Body(0.90f, 4.2f, 11), new Home(3, 1, -1f, -1f, 1.6f, 3.4f), new Taste(0.3f, 0.5f, 0.9f, 0.35f, 17, 2),
            new Might(1.37f, 0.027f, 2.8f, 2.4f),
            habit(Manner.RUN, 3, 1.4, 2.2, 0.95), habit(Manner.SIDE, 3, 1.0, 1.8, 0.95), habit(Manner.SULK, 2, 1.2, 2.0, 0.95),
            habit(Manner.REST, 3, 0.8, 1.2, 0.3)),
    SQUID(new Body(0.80f, 2.4f, 12), new Home(3, 1, 6.0f, 11.0f, 1.3f, 4.4f), new Taste(1.0f, 0.4f, 0.2f, 0.20f, 14, 2),
            new Might(1.67f, 0.026f, 3.2f, 2.0f),
            habit(Manner.JERK, 5, 1.8, 3.0, 1.0), habit(Manner.COME, 1, 0.5, 0.9, 0.7), habit(Manner.DIVE, 2, 0.6, 1.1, 1.0),
            habit(Manner.REST, 3, 0.7, 1.1, 0.3)),
    SWORDFISH(new Body(1.30f, 7.5f, 16), new Home(2, 1, 0.6f, 3.0f, 3.4f, 7.5f), new Taste(0.1f, 0.9f, 0.1f, 0.25f, 12, 1),
            new Might(1.59f, 0.025f, 5.6f, 1.8f),
            habit(Manner.RUN, 5, 1.0, 2.0, 1.0), habit(Manner.SIDE, 3, 0.8, 1.4, 1.0), habit(Manner.JUMP, 2, 1.3, 1.3, 1.0),
            habit(Manner.COME, 1, 0.6, 1.0, 1.0), habit(Manner.REST, 3, 0.7, 1.1, 0.35)),
    SUNFISH(new Body(1.20f, 11f, 18), new Home(1, 1, 1.5f, 3.5f, 0.8f, 2.4f), new Taste(0.7f, 0.1f, 0.9f, 0.60f, 18, 3),
            new Might(1.69f, 0.021f, 1.8f, 2.6f),
            habit(Manner.DIVE, 4, 1.4, 2.4, 1.0), habit(Manner.SULK, 3, 1.4, 2.2, 0.95), habit(Manner.SIDE, 2, 1.0, 1.6, 0.9),
            habit(Manner.REST, 3, 0.9, 1.4, 0.3));

    /** How long it is, blocks; what one weighs that is as they mostly are, kilograms; and the pearls for that. */
    public record Body(float length, float weight, int pearls) {}

    /**
     * How many there are, in schools of how many; how deep (−1 is on the sand, −2 in the wreck); and how fast it swims about
     * and flees.
     */
    record Home(int schools, int members, float high, float deep, float speed, float flees) {}

    /**
     * How it likes each lure, 0 to 1; how shy it is of noise; and at the bite, for how many ticks it holds on, and how often
     * at the most it nibbles before.
     */
    record Taste(float bead, float spoon, float crumb, float shy, int holds, int nibbles) {}

    /**
     * How hard it pulls, by what the first line bears; how much of it tires away in a second of being held; how fast it goes
     * at the line; and for how long it may have a slack line before it is rid of the hook, seconds.
     */
    record Might(float pull, float tires, float speed, float slack) {}

    public final Body body;
    final Home home;
    final Taste taste;
    final Might might;
    final List<Habit> habits;

    Kind(Body body, Home home, Taste taste, Might might, Habit... habits) {
        this.body = body;
        this.home = home;
        this.taste = taste;
        this.might = might;
        this.habits = List.of(habits);
    }

    public static Kind at(int index) {
        return values()[Math.floorMod(index, values().length)];
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public float likes(LureKind lure) {
        return switch (lure) {
            case BEAD -> taste.bead;
            case SPOON -> taste.spoon;
            case CRUMB -> taste.crumb;
        };
    }

    /** For how many ticks the bite may be answered. */
    public int holds() {
        return taste.holds;
    }

    /** How deep one finds it: the least and the most, below 0 for those who are on the sand or in the wreck. */
    public float high() {
        return home.high;
    }

    public float deep() {
        return home.deep;
    }

    public boolean isOnSand() {
        return home.high == -1f;
    }

    public boolean isInWreck() {
        return home.high == -2f;
    }

    public int count() {
        return home.schools * home.members;
    }

    /** Whether it leaves the water when it can. */
    public boolean jumps() {
        return habits.stream().anyMatch(habit -> habit.manner() == Manner.JUMP);
    }
}
