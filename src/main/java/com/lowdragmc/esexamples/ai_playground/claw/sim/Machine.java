package com.lowdragmc.esexamples.ai_playground.claw.sim;

/**
 * The machine's measures, in blocks. The space of the game is the machine's own: the middle of the heap's floor is 0,
 * the player stands at +z and looks to -z, so right is +x and up is +y. A model file has the same axes.
 */
public final class Machine {
    /** The heap's floor above the ground the machine stands on. */
    public static final float FLOOR = 1.1f;
    /** From the middle to the glass. */
    public static final float HALF = 0.86f;
    /** The carriage's height above the heap's floor. */
    public static final float RAIL = 1.95f;
    /** The glass's top above the heap's floor. */
    public static final float TOP = 2.05f;
    /** The chute is the corner beyond these two: x below the first, z above the second. */
    public static final float CHUTE_X = -0.3f;
    public static final float CHUTE_Z = 0.3f;
    /** The low wall round the chute. */
    public static final float CHUTE_WALL = 0.34f;
    public static final float WALL_THICK = 0.03f;
    /** A toy whose trunk is this far below the floor is won. */
    public static final float WON_BELOW = -0.3f;
    /** How far from the middle the carriage drives, along either rail. */
    public static final float REACH = 0.58f;
    /** Where the carriage waits and lets go: over the chute's middle. */
    public static final float HOME_X = (CHUTE_X - HALF) / 2f;
    public static final float HOME_Z = (CHUTE_Z + HALF) / 2f;

    private Machine() {
    }

    public static boolean overChute(double x, double z) {
        return x < CHUTE_X && z > CHUTE_Z;
    }
}
