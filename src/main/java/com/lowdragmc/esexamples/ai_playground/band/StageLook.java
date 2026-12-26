package com.lowdragmc.esexamples.ai_playground.band;

/**
 * What the stage's own materials take. All that changes with the music (lights, beats, levels) is on one small picture, the
 * board, that every material of the stage reads: it is written once a frame, however many things are drawn by it.
 */
public final class StageLook {

    /** The picture of how open, how rough and how metal a surface is, in red, green and blue. */
    public static final String SURFACE = "Surface";
    /** The board, a picture of numbers: see {@link Board}. */
    public static final String BOARD = "Board";
    /** 1 for what has the day's and the lanterns' light baked into its corners' colours. */
    public static final String BAKED = "Baked";
    /** A colour its picture is dyed with. */
    public static final String DYE = "Dye";
    /** How much a surface shimmers like the inside of a shell. */
    public static final String PEARL = "Pearl";
    /** What shines of itself: how bright by day and in a show, and how much of that goes with the beat. */
    public static final String LIT = "Lit";
    /** What a thing glows with by itself: a colour, and in its alpha how strong. */
    public static final String GLOW = "Glow";
    /** How brightly it shows its own colours in a show, wherever the light is. */
    public static final String SHINES = "Shines";
    /** Which pair of lamps something shines with, from 1, or 0 for none. */
    public static final String LAMP = "Lamp";

    /** What the board's pixels hold, four numbers each. */
    public enum Board {
        /** How far it is a show, 0 to 1; the beat with its fraction, within 64; how wild it is; the great croak. */
        SHOW,
        /** Where the stage is in the level, and how far it is turned. */
        WHERE,
        /** The colour of the pair of lamps in front, in the middle and behind, 1 being white. */
        LAMP_1,
        LAMP_2,
        LAMP_3,
        /** Where the left lamp of each pair shines, on the stage; the right one mirrors it. How narrow is last. */
        AIM_1,
        AIM_2,
        AIM_3,
        /** What the shell's ribs shine with onto the band from behind. */
        RIBS,
        /** A flash over everything. */
        FLASH,
        /** How high the light is in each of the eleven ribs. */
        LEVELS_1,
        LEVELS_2,
        LEVELS_3,
        /** The ribs' colours at the hinge and at the rim. */
        RIB_LOW,
        RIB_HIGH,
        /** How far the night has fallen; the mirrored ball; lightning; the mood. */
        NIGHT,
        /** By string: how hard it swings, how bright it is where one strikes, and whether a long note is held on it. */
        PLUCKED,
        STRUCK,
        HELD,
        /** The part that leads: a ring of light about it, x and depth, how strong. */
        LEADS
    }

    private StageLook() {}
}
