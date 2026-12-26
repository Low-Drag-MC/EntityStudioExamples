package com.lowdragmc.esexamples.ai_playground.colossus.rules;

/** Somebody's health: struck down at none, and coming back by itself once they are left alone. */
public final class Vitals {

    public static final float WHOLE = 100f;
    /** Ticks unhurt before it comes back, and how much a second. */
    public static final int LEFT_ALONE = 120;

    public static final float COMES_BACK = 4f;

    public float health = WHOLE;
    private int unhurt;

    public void hurt(float by) {
        if (by > 0f) {
            health = Math.max(0f, health - by);
            unhurt = 0;
        }
    }

    public void tick() {
        if (++unhurt > LEFT_ALONE && health > 0f) {
            health = Math.min(WHOLE, health + COMES_BACK / 20f);
        }
    }

    public boolean isDown() {
        return health <= 0f;
    }

    public void restore() {
        health = WHOLE;
        unhurt = 0;
    }
}
