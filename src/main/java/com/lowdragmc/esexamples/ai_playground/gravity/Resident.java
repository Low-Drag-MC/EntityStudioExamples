package com.lowdragmc.esexamples.ai_playground.gravity;

/** What a game puts into its room, and which takes from it which way to fall. */
interface Resident {

    /** Server, before it has ticked. */
    void moveIn(Round round);
}
