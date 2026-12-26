package com.lowdragmc.esexamples.ai_playground.gravity;

/** The names the materials of the packing room and the code that lights it have to agree on. */
public final class RoomLook {

    /** What the shaders read, a row of four numbers each ({@code client.Board}). Places are in the room's own axes. */
    public enum Board {
        /** Where the middle of the floor is in the level, and how far the room is turned about it, radians. */
        WHERE,
        /** Where things fall, a direction that swings into its place after a turn; and how much the tea sloshes. */
        DOWN,
        /** The side that is down, how ready the panels are, how grave it is, and seconds since a turn. */
        NOW,
        /** From where a turn runs over the tiles, and how far it has come, blocks. */
        WAVE,
        /** The colour of that, and how strong it is. */
        WAVE_DYE,
        /** The ring that runs out from the General's fists: its middle, and how far it has come, 0 while there is none. */
        QUAKE,
        /** How bright the panels of the first four sides are, and of the other two. */
        PANELS,
        PANELS_TOO,
        /** The first of {@link #LAMPS} lanterns: where, and how bright. */
        LAMP,
        /** The first of {@link #LIGHTS} lights that come and go, two rows each: where and how far; colour and strength. */
        LIGHT,
        /** The first of {@link #BODIES} bodies that stand in the light: where, and how thick. */
        BODY;

        /** The row it begins at. */
        public int row() {
            return switch (this) {
                case LIGHT -> LAMP.row() + LAMPS;
                case BODY -> LIGHT.row() + 2 * LIGHTS;
                default -> ordinal();
            };
        }
    }

    public static final int LAMPS = 8;
    public static final int LIGHTS = 8;
    public static final int BODIES = 24;
    /** How many rows there are in all. */
    public static final int ROWS = Board.BODY.row() + BODIES;

    public static final String BOARD = "Board";
    /** Occlusion, roughness and metal in one picture. */
    public static final String SURFACE = "Surface";
    /** Where it has been mended, and when each crack came. */
    public static final String CRACKS = "Cracks";
    /** From 0, whole, to 1, cracked all over. */
    public static final String CRACKED = "Cracked";
    /** 1 for what the room's own light falls on, 0 for what the sky's does. */
    public static final String INDOORS = "Indoors";
    /** What its own light is dyed, and how strong that is in alpha: 1 is as it was painted, and it goes to 4. */
    public static final String DYE = "Dye";
    /** A light over all of it: when it is hit, and before it bursts. */
    public static final String FLASH = "Flash";
    /** The colours of a glaze, and of what is painted under it. */
    public static final String GLAZE = "Glaze";
    public static final String INK = "Ink";
    /** 1 for mother of pearl in the place of ink. */
    public static final String PEARL = "Pearl";
    /** The side whose panel it is, or −1. */
    public static final String SIDE = "Side";
    /** The colour of what only shines. */
    public static final String TINT = "Tint";

    private RoomLook() {}
}
