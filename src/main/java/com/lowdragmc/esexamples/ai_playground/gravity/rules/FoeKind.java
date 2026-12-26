package com.lowdragmc.esexamples.ai_playground.gravity.rules;

/** What hunts the players. */
public enum FoeKind {
    /** Runs along whichever side is down and strikes who it reaches. Falls with everything else. */
    WALKER(60f, 100, 12f, 20),
    /** Hangs in the air and shoots. Flips throw it off for a moment, and into whatever is under it. */
    DRONE(40f, 150, 8f, 36),
    /** A jar three times as tall as the others. No gun hurts it: it has to fall, as often as its health says. */
    GENERAL(3f, 1500, 28f, 16);

    /** How near a walker comes to strike, from the middle of one to the middle of the other. */
    public static final float REACH = 1.9f;
    /** Ticks from a walker's lunge to its blow: the time to step away. */
    public static final int WINDUP = 9;
    public static final float WALKER_SPEED = 5.6f;

    /** How long a flip leaves a drone falling, ticks. */
    public static final int STALL = 18;
    /** How high over the side that is down a drone hangs. */
    public static final float HOVER = 5f;
    public static final float DRONE_SPEED = 5f;
    /** How fast its bolt flies, blocks/s: slow enough to be stepped out of the way of. */
    public static final float BOLT_SPEED = 16f;
    /** How much of a player's running a drone reckons with: all of it, and only turning about helps. */
    public static final float LEAD = 0.7f;

    /** How long whoever comes takes to be up and about, ticks. */
    public static final int RISE = 26;

    private final float health;
    private final int points;
    private final float damage;
    private final int interval;

    FoeKind(float health, int points, float damage, int interval) {
        this.health = health;
        this.points = points;
        this.damage = damage;
        this.interval = interval;
    }

    public float health() {
        return health;
    }

    public int points() {
        return points;
    }

    /** What one blow or bolt takes from a player. */
    public float damage() {
        return damage;
    }

    /** Ticks from one blow or bolt to the next. */
    public int interval() {
        return interval;
    }

    public static FoeKind at(int index) {
        return index >= 0 && index < values().length ? values()[index] : WALKER;
    }
}
