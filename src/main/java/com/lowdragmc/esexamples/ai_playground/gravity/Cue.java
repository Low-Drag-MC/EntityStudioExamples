package com.lowdragmc.esexamples.ai_playground.gravity;

/**
 * What happens in the room for eyes and ears, sent to every client in it. Nothing of the game hangs on one: they are what
 * effects and sounds are played for ({@code client.Show}).
 */
public enum Cue {
    /** {@code who} shot from {@code from} to {@code to}. */
    PULSE,
    ORB_THROWN,
    /** An orb of glue burst at {@code from}; {@code amount} is how far it reached, blocks. */
    BURST,
    /** A barrel of fireworks did. */
    FIREWORK,
    /** The fuse of the barrel {@code who} burns. */
    FUSE,
    /** The loose thing {@code who} hit something at {@code from}; {@code amount} is how fast. */
    KNOCK,
    TETHER_TOOK,
    TETHER_THREW,
    /** The panel at {@code from} was hit; the room turns in a moment. {@code amount} is the side that will be down. */
    PANEL,
    /** The room has turned: {@code amount} is the side that is down now. */
    TURNED,
    /** {@code who} landed or was hit at {@code from}, and is hurt; {@code amount} is by how much. */
    FOE_HURT,
    /** At {@code from}, by {@code who}; {@code amount} is the points, below zero when gravity did it. */
    FOE_DIED,
    /** {@code who}, about to be gone, breaks into pieces while it goes at {@code to} blocks/s; {@code amount} is how hard. */
    BROKEN,
    WINDUP,
    /** A shot at {@code from} did {@code who} no harm. */
    GLANCED,
    /** The General's fists are down at {@code from}: a ring runs out from there over the side {@code amount}. */
    SLAM,
    SWEEP,
    SPEW,
    ROAR,
    /** The General would not fall: {@code who} holds on to what was the ground. */
    HELD_ON,
    /** They have fallen for the {@code amount}th time, and cracked. */
    CRACKED,
    BOLT_SHOT,
    BOLT_HIT,
    PLAYER_HURT,
    PLAYER_DOWN,
    /** Wave {@code amount} is about to come. */
    READY,
    WAVE,
    WON,
    LOST;

    static Cue at(int index) {
        return index >= 0 && index < values().length ? values()[index] : PULSE;
    }
}
