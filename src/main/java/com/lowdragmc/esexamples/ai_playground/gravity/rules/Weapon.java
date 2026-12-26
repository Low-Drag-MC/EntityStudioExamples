package com.lowdragmc.esexamples.ai_playground.gravity.rules;

/** The three guns: what a shot of each does, and how long until the next. */
public enum Weapon {
    /** Quick and exact, and the one to shoot panels with. */
    PULSE(4, 12f),
    /** A heavy orb that falls as everything does, and bursts. */
    ORB(24, 80f),
    /** Takes hold of what lies about, and throws it. It hurts nobody by itself. */
    TETHER(6, 0f);

    /** How far a pulse reaches, blocks; across the room from any corner. */
    public static final float PULSE_RANGE = 48f;
    /** How wide a pulse is: a near miss counts for this much. */
    public static final float PULSE_RADIUS = 0.2f;

    /** How fast an orb leaves the gun, blocks/s, and how hard it falls, as a part of what pulls at everything else. */
    public static final float ORB_SPEED = 20f;
    public static final float ORB_WEIGHT = 0.5f;
    /** How long an orb lies about before it bursts by itself, ticks. */
    public static final int ORB_FUSE = 50;
    /** How far a burst reaches, blocks. */
    public static final float BURST_RADIUS = 4.5f;
    /** How hard a burst throws what is loose, blocks/s in its middle. */
    public static final float BURST_PUSH = 16f;

    /** How far the tether reaches, where it holds things, and how fast it throws them. */
    public static final float TETHER_RANGE = 16f;
    public static final float TETHER_HOLD = 3.2f;
    public static final float TETHER_THROW = 28f;

    private final int interval;
    private final float damage;

    Weapon(int interval, float damage) {
        this.interval = interval;
        this.damage = damage;
    }

    /** Ticks from one shot to the next. */
    public int interval() {
        return interval;
    }

    public float damage() {
        return damage;
    }

    /** The gun at {@code index} of {@link #values()}; the first for an index that is none, as off the wire. */
    public static Weapon at(int index) {
        return index >= 0 && index < values().length ? values()[index] : PULSE;
    }
}
