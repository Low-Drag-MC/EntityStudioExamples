package com.lowdragmc.esexamples.ai_playground.fishing.rules;

/** A number on its way from one value to another, told once: everybody works out by the time how far it has come. */
public record Change(float from, float to, int start, int ticks) {

    public static Change still(float at) {
        return new Change(at, at, 0, 1);
    }

    public float at(double tick) {
        float part = (float) Math.clamp((tick - start) / Math.max(1, ticks), 0.0, 1.0);
        return from + (to - from) * part * part * (3f - 2f * part);
    }

    /** From where it is now to {@code to}. */
    public Change towards(float to, int now, int ticks) {
        return new Change(at(now), to, now, ticks);
    }

    public boolean isOver(int tick) {
        return tick >= start + ticks;
    }
}
