package com.lowdragmc.esexamples.ai_playground.colossus.body;

/** What a player asks for in one tick, as their keys and their view say it. */
public final class Want {

    /** To the right and ahead as the view has them, −1 to 1. */
    public float right;

    public float ahead;
    /** Where the view looks, Minecraft's degrees. */
    public float yaw;

    public boolean jump;
    /** Hanging on tight. */
    public boolean hold;
    /** Letting go; on the ground, a roll. */
    public boolean drop;
    /** The sword held up, and plunged in as it is let go. */
    public boolean strike;

    public boolean moves() {
        return right * right + ahead * ahead > 0.01f;
    }

    public void copyFrom(Want from) {
        right = from.right;
        ahead = from.ahead;
        yaw = from.yaw;
        jump = from.jump;
        hold = from.hold;
        drop = from.drop;
        strike = from.strike;
    }
}
