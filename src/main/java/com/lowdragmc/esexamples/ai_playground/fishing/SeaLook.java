package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import java.util.List;
import org.joml.Vector3f;

/** The names the materials in the bottle and the code that tells them how it stands have to agree on. */
public final class SeaLook {

    /** What the shaders may read, a row of four numbers each ({@code client.Board}). Places are the rules' own. */
    public enum Board {
        /** Where the rules' zero (the calm water at the neck) is in the level, and how far the bottle is turned, radians. */
        WHERE,
        /** 1 while it is seen from within; from night, 0, to day, 1; from calm, 0, to storm, 1; and a flash of lightning. */
        NOW,
        /** Seconds, starting again from 0 every hour of play; how much rain falls; how many steps better the boats' lamps are; 1 while the Old One is about. */
        TIME,
        /** Each boat: x, z, which way it looks, and 1 while it floats. No water is drawn within it. */
        BOAT,
        /** Its height, its bow up and its side of +x down, radians, and how fast it goes. */
        BOAT_LIES,
        /** Each line's cork or the place where it goes into the water: x, z, seconds since it fell there, how hard it pulls. */
        CORK,
        /** The Old One's lamp: where, and how bright. */
        LAMP,
        /** Its head: x, y, z, and how fast it goes. */
        OLD,
        /** Each of the water's waves: how it runs along x and z, radians a block; how high; where in its round. */
        WAVE,
        /** The way the Old One's lamp throws its light, x and z of a length of 1; and the way to the last lightning, the same. */
        BEAM;

        /** The row it begins at. */
        public int row() {
            return switch (this) {
                case WHERE, NOW, TIME -> ordinal();
                case BOAT -> 3;
                case BOAT_LIES -> 5;
                case CORK -> 7;
                case LAMP -> 11;
                case OLD -> 12;
                case WAVE -> 13;
                case BEAM -> 18;
            };
        }
    }

    /** How many rows the board has room for: a picture of another width is none. */
    public static final int ROWS = 64;

    /** The parameter of a material that is told the numbers. */
    public static final String BOARD = "Board";
    /** A model's pictures beside its colour, whose alpha is less where it glows: how it leans, and what it is made of. */
    public static final String LEAN = "Lean";
    public static final String STUFF = "Stuff";
    /** What of the moon, of the pier's lanterns and of the sky gets to a thing that stands still. */
    public static final String FALLS = "Falls";
    /** The painted sky by night and by morning, its moon, the clouds of the storm, small waves, and the light under water. */
    public static final String NIGHT = "Night";
    public static final String MORNING = "Morning";
    public static final String MOON = "Moon";
    public static final String CLOUDS = "Clouds";
    public static final String RIPPLES = "Ripples";
    public static final String SEA_LIGHT = "SeaLight";
    /** How many times a block a picture that goes on and on is repeated. */
    public static final String TIMES = "Times";
    /** How rough a thing is that has no picture to tell it, and how much of a metal. */
    public static final String ROUGH = "Rough";
    public static final String METAL = "Metal";

    /** Where the moon stands and where the sun comes up, as in tools/ai_playground/fishing/sky.py. */
    public static final Vector3f TO_MOON = new Vector3f(-0.30f, 0.42f, 0.86f).normalize();
    public static final Vector3f TO_SUN = new Vector3f(0.16f, 0.13f, 0.98f).normalize();

    /** The pier's lanterns: on its post, over the counter, at the jetty's end, at the door. The models hang them there. */
    public static final List<Vector3f> LANTERNS = List.of(
            new Vector3f(-0.95f, Bottle.DECK + 2.30f, 6.55f),
            new Vector3f(2.55f, Bottle.DECK + 1.95f, 4.60f),
            new Vector3f(1.00f, Bottle.DECK + 1.45f, 13.55f),
            new Vector3f(1.20f, Bottle.DECK + 1.50f, -7.42f));
    /** A boat's lamp, on a pole at its stern: how far before its middle, and how high over the water. */
    public static final float LAMP_AHEAD = -1.45f;
    public static final float LAMP_HIGH = 1.30f;

    /** The models with pictures of their own beside the fish, by the names of their materials. */
    public static final List<String> PIER = List.of("deck", "hut", "neck");
    public static final List<String> SETS = List.of("boat", "tackle", "sunk");
    public static final List<String> OLD_ONE = List.of("old_one_head", "old_one_body", "old_one_isle");

    /** The pictures that go on and on. */
    public static final List<String> TILES = List.of("sky_night", "sky_dawn", "clouds", "ripples", "light", "sand", "sand_normal", "rock", "rock_normal", "cork",
            "cork_normal", "plank", "plank_normal", "strakes", "strakes_normal", "canvas", "plaque", "moon");

    private SeaLook() {}
}
