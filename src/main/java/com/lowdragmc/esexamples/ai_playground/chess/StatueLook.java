package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;

/** What of a statue's material changes while it is played with. */
public final class StatueLook {

    /** The picture of how open, how rough and how metal its surface is, in red, green and blue. */
    public static final String SURFACE = "Surface";
    /** The light round its outline: a colour, and in its alpha how strong. */
    public static final String RIM = "Rim";
    /** How much of it has come out of the ground, from the feet up: 1 is all of it. */
    public static final String RISEN = "Risen";
    /** How far it is cracked, glowing from within: 0 is whole. */
    public static final String CRACKS = "Cracks";

    private static final float[] IVORY = {0.36f, 0.86f, 1f};
    private static final float[] EMBER = {1f, 0.42f, 0.10f};

    private StatueLook() {}

    /** What {@code side}'s stone glows with: red, green and blue. */
    public static float[] glow(Side side) {
        return (side == Side.WHITE ? IVORY : EMBER).clone();
    }
}
