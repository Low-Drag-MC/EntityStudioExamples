package com.lowdragmc.esexamples.ai_playground.colossus.body;

/** What a piece of the giant's outside is to somebody on it. */
public enum Surface {
    /** Fur of moss: gripped at any slope. */
    MOSS,
    /** A rim or a shelf: rested on, and gripped by its edges. */
    LEDGE,
    /** Bare stone: walked on where it lies flat, slid off where it is steep. */
    SMOOTH;

    public boolean climbable() {
        return this != SMOOTH;
    }
}
