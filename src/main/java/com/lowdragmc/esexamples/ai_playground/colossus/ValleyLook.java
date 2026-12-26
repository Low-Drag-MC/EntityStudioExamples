package com.lowdragmc.esexamples.ai_playground.colossus;

import java.util.List;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The names the materials of the valley and the code that lights it have to agree on. */
public final class ValleyLook {

    /** What the shaders read, a row of four numbers each ({@code client.Slate}). Places are in the arena's own axes. */
    public enum Board {
        /** Where the arena's middle is in the level, and 1 if there is anybody who writes all this. */
        WHERE,
        /** Towards the sun, or the moon at night, and how much of it the clouds let through. */
        SUN,
        /** Its colour, and how much it is day. */
        SUN_DYE,
        /** What comes from the sky, and from the ground. */
        SKY,
        GROUND,
        /** The sky where it meets the land, and how much of a dusk or a dawn it is; and right above, and how it rains. */
        HORIZON,
        ZENITH,
        /** Where the wind blows to and how hard, and the seconds it has blown. */
        WIND,
        /** The wave a stomp sends over the ground: its middle, how high it still is, and how far it has come. */
        WAVE,
        /** Where the valley began to blossom, how much there is of it before that, and how far it has come. */
        BLOOM,
        /** How bright each of the carvings is, four and four. */
        GLOWS,
        GLOWS_TOO,
        /** The colour of their light, and how much of the giant is free, 0 to 1. */
        GLOW_DYE,
        /** Whom one looks at, and 1 while what is between them and one's eye is to be seen through. */
        WATCHED,
        /** The first of {@link #SWAYS}: how far behind the giant's movement what hangs on it is. */
        SWAY,
        /** The first of {@link #LIMBS} limbs that stand in the sun, two rows each: one end and how thick, the other end. */
        LIMB,
        /** The first of {@link #BODIES} people: where, and how wide. */
        BODY,
        /** The first of {@link #LIGHTS} lights, two rows each: where and how far it reaches, its colour and how strong. */
        LIGHT;

        /** The row it begins at. */
        public int row() {
            return switch (this) {
                case LIMB -> SWAY.row() + SWAYS;
                case BODY -> LIMB.row() + 2 * LIMBS;
                case LIGHT -> BODY.row() + BODIES;
                default -> ordinal();
            };
        }
    }

    /** What of it hangs from the head, from the left shoulder, from the hips; and what does not. */
    public static final int SWAYS = 4;

    public static final int LIMBS = 20;
    /** Which of the limbs is the giant's middle, that all the others are round; the last is the boulder. */
    public static final int HIPS = 14;
    public static final int BODIES = 8;
    public static final int LIGHTS = 5;
    /** How many rows there are in all. */
    public static final int ROWS = Board.LIGHT.row() + 2 * LIGHTS;

    /** Where the flames of the stone lanterns are: they burn by night. */
    public static final List<Vector3fc> LAMPS = List.of(
            new Vector3f(3.4f, 1.62f, 40.5f),
            new Vector3f(-3.4f, 1.62f, 40.5f),
            new Vector3f(27.5f, 1.62f, 28f),
            new Vector3f(-27.5f, 1.62f, 28f),
            new Vector3f(38.5f, 1.62f, -8f),
            new Vector3f(-38.5f, 1.62f, -8f),
            new Vector3f(17f, 1.62f, -35f),
            new Vector3f(-17f, 1.62f, -35f));

    /** From the middle, how far one is still in the valley and sees what lies round it, and how far up. */
    public static final float SEEN_WITHIN = 58f;

    public static final float SEEN_BELOW = 70f;

    public static final String BOARD = "Board";
    /** Which way a stuff leans, how high it is, how rough. */
    public static final String RELIEF = "Relief";
    /** What a bare twig bears before it blossoms. */
    public static final String TWIGS = "Twigs";
    /** What is under the grass where nothing grows. */
    public static final String EARTH = "Earth";
    public static final String EARTH_RELIEF = "EarthRelief";
    public static final String TINT = "Tint";
    /** How much of a metal it is. */
    public static final String METAL = "Metal";
    /** 1 for what is the giant's own and blossoms as it is freed, 0 for what the valley's wave does. */
    public static final String OWN = "Own";
    /** 1 for what only comes out of the ground as the wave passes. */
    public static final String SPROUTS = "Sprouts";
    /** A light of its own over all of it. */
    public static final String SHINE = "Shine";
    /** Heaps of cloud, finer ones, drawn ones. */
    public static final String CLOUDS = "Clouds";

    private ValleyLook() {}
}
