package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

/** A reel in the middle of the floor: whoever stands there alone for a while has it, and a few buttons and matches come of it. */
public final class Camp extends Thing {

    /** How near one has to stand. */
    public static final float WIDE = 0.95f;
    /** Until it changes hands, once nobody else is there. */
    static final int TAKES = 5 * World.STEPS;
    /** So often it gives, and how much. */
    static final int GIVES_EACH = 4 * World.STEPS;
    static final int BUTTONS = 3;
    static final int MATCHES = 2;

    @Nullable
    Side owner;
    /** Who is taking it, and how far they are. */
    @Nullable
    Side taker;
    int taken;

    Camp(int id, float x, float z) {
        super(id, x, z);
    }

    @Nullable
    public Side owner() {
        return owner;
    }

    @Nullable
    public Side taker() {
        return taker;
    }

    /** How much of it the taker has, up to 1. */
    public float progress() {
        return (float) taken / TAKES;
    }

    @Override
    float gap(float x, float z) {
        return (float) Math.sqrt((x - this.x) * (x - this.x) + (z - this.z) * (z - this.z));
    }
}
