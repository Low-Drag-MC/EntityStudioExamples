package com.lowdragmc.esexamples.ai_playground.claw.rules;

/**
 * Clutch is cheered on while it lifts the Big One: claps in time give it spirit, and spirit is what its fingers hold
 * with. The beat is the machine's tick, so everybody hears the same one, each as late as their picture is.
 */
public final class Cheer {
    /** Ticks from beat to beat. */
    public static final int BEAT = 10;
    /** How far beside the beat a clap may be, seconds: well, and still. */
    public static final float WELL = 0.075f;
    public static final float STILL = 0.14f;
    /** A clap later than this many ticks is not taken any more. */
    private static final int LATE = 14;
    private static final float DECAY = 0.0145f;
    private static final float WEAK = 0.45f;
    private static final float STRONG = 1.7f;
    /** What each time it has lost the Big One adds to its force, and how many times count. */
    static float RESOLVE = 0.2f;
    public static final int RESOLVED = 4;

    private boolean on;
    private int began;
    private float spirit;
    private int lastBeat = -1;
    private int lost;

    /** @param lost how many times it has had the Big One and lost it: it is more set on it each time */
    public void begin(int tick, int lost) {
        on = true;
        this.lost = Math.min(lost, RESOLVED);
        began = tick;
        spirit = 0.55f;
        lastBeat = -1;
    }

    public void end() {
        on = false;
    }

    public boolean isOn() {
        return on;
    }

    public int began() {
        return began;
    }

    /** 0 to 1. */
    public float spirit() {
        return spirit;
    }

    /** What the claw's force is multiplied by. */
    public float strength() {
        return on ? (WEAK + (STRONG - WEAK) * spirit) * (1f + RESOLVE * lost) : 1f;
    }

    public void tick() {
        if (on) {
            spirit = Math.max(0f, spirit - DECAY);
        }
    }

    /** The nearest beat to a time, in ticks since it began. */
    public static int beatAt(float ticks) {
        return Math.round(ticks / BEAT);
    }

    /** How far beside it that is, seconds. */
    public static float beside(float ticks) {
        return (ticks - beatAt(ticks) * BEAT) / 20f;
    }

    /** Whether a clap to that beat counts now: nobody has clapped to it yet, and it can be heard at this time. */
    boolean takes(int now, int beat) {
        // long: any number may come over the line
        long late = now - began - (long) beat * BEAT;
        return on && beat > lastBeat && late <= LATE && late >= -4;
    }

    /**
     * A clap, as the clapping one heard the beat.
     *
     * @param now the machine's tick
     * @return whether it was in time; a beat counts once, for however many clap
     */
    public boolean clap(int now, int beat, float beside) {
        if (!takes(now, beat)) {
            return false;
        }
        lastBeat = beat;
        float off = Math.abs(beside);
        if (off > STILL) {
            spirit = Math.max(0f, spirit - 0.08f);
            return false;
        }
        spirit = Math.min(1f, spirit + (off <= WELL ? 0.24f : 0.15f));
        return true;
    }
}
