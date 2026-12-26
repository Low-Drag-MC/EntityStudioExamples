package com.lowdragmc.esexamples.ai_playground.gravity;

/** How one of the game's bodies looks and sounds on a client, and for the player's own what they do with it. */
public interface Shown {

    void tick();

    void frame(float seconds);

    void close();
}
