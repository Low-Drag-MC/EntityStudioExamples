package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import org.joml.Vector3f;

/** One that swims. */
public final class Fish {

    public enum Mood {
        ROAMS,
        /** Comes to a lure, goes round it, touches it, has it in its mouth. */
        COMES,
        CIRCLES,
        NIBBLES,
        BITES,
        /** On the hook. */
        FAST,
        FLEES,
        /** Out of the water for good; another one comes in time. */
        CAUGHT
    }

    public final int id;
    public final Kind kind;
    /** By how much it is bigger than they mostly are, about 0.75 to 1.4. */
    public float size = 1f;
    public final Vector3f at = new Vector3f();
    public float yaw;
    public float pitch;
    public float speed;
    /** How fast it turns, radians a second. */
    public float turns;
    public Mood mood = Mood.ROAMS;
    int since;
    /** Ticks this mood lasts. */
    int lasts;
    int touches;
    /** It does not look at a lure before this tick. */
    int wary;
    final Vector3f goal = new Vector3f();
    int goalUntil;
    Tackle lure;
    final School school;
    /** Its place in the school. */
    final Vector3f place = new Vector3f();
    /** What the clients were told of it last. */
    public Track told;

    Fish(int id, Kind kind, School school) {
        this.id = id;
        this.kind = kind;
        this.school = school;
    }

    void feels(Mood next, int lasts) {
        mood = next;
        since = 0;
        this.lasts = lasts;
    }

    public float weight() {
        return weight(kind, size);
    }

    /** A fish half as long again weighs three times as much. */
    public static float weight(Kind kind, float size) {
        return kind.body.weight() * size * size * size;
    }

    public float length() {
        return kind.body.length() * size;
    }

    public boolean isTempted() {
        return mood == Mood.COMES || mood == Mood.CIRCLES || mood == Mood.NIBBLES || mood == Mood.BITES;
    }

    /** Where some swim together to. */
    static final class School {
        final Vector3f at = new Vector3f();
        final Vector3f goal = new Vector3f();
        int goalUntil;
        /** Till when it is scattered. */
        int scattered;
        float yaw;
        float pitch;
    }
}
