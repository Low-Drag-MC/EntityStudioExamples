package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

/** What a unit is for: both sides have one of each. */
public enum Role {
    /** Gathers and builds. */
    WORKER,
    /** Fights hand to hand. */
    FIGHTER,
    /** Fights from a distance, and breaks soon. */
    SHOOTER,
    /** Slow, and the end of buildings. */
    SIEGE,
    /** One at a time, worth a troop. */
    HERO;

    /** Goes to a fight by itself. */
    public boolean fights() {
        return this != WORKER;
    }
}
