package com.lowdragmc.esexamples.ai_playground.tabletop;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The room round the battlefield, and the names its materials and the code that lights it have to agree on. Places are the
 * board's: from the middle of its floor, x to the right, y up, z towards who stands before it.
 */
public final class NurseryLook {

    /** What the shaders read, a row of four numbers each ({@code client.Slate}). */
    public enum Row {
        /** Where the middle of the floor is in the level, and 1 if there is anybody who writes all this. */
        WHERE,
        /** The cosine and sine of how far the board is turned, the seconds it has been there, and 1 for who commands. */
        TURN,
        /** Where the lamp's light comes from for the floor, and how strong it is; its colour. */
        LAMP,
        LAMP_DYE,
        /** Towards the moon, and how strong it is; its colour. */
        MOON,
        MOON_DYE,
        /** What light there is from above, and from the floor. */
        ABOVE,
        BELOW,
        /** The first of {@link #LIGHTS} lights, two rows each: where and how far it reaches, its colour and how strong. */
        LIGHT
    }

    public static final int LIGHTS = 10;
    /** How many rows there are in all. */
    public static final int ROWS = Row.LIGHT.ordinal() + 2 * LIGHTS;

    /** {@link Row}, as a picture of one row. */
    public static final String BOARD = "Board";
    /** How high it is over every place of the floor round the field: what throws shadows on it. 255 is {@link #HIGHEST}. */
    public static final String RELIEF = "Relief";
    /** Up to which height every place of the floor lies in the lamp's shadow and the moon's, each with how far behind what throws it. */
    public static final String SHADE = "Shade";
    /** What the battle has left on the floor. */
    public static final String TRACES = "Traces";
    /** How the room's own light falls, baked: {@code tools/ai_playground/tabletop/light.py}. */
    public static final String FALLS = "Falls";
    /** A model's other pictures: how it leans; its shade, roughness and metal. The first has its glow in its alpha. */
    public static final String LEAN = "Lean";
    public static final String STUFF = "Stuff";
    /** 1 for what stands round the field: it lies in its own shade, and gives way to who looks past it. */
    public static final String STANDS = "Stands";
    /** How high a model is, which its pieces are put on by. */
    public static final String HIGH = "High";

    /** Blocks the relief and the traces cover, about the floor's middle, and texels to a block of each. */
    public static final float COVERS_X = 18.5f;
    public static final float COVERS_Z = 14.5f;
    public static final int RELIEF_FINE = 48;
    public static final int TRACES_FINE = 20;
    public static final float HIGHEST = 2.55f;
    /** What 255 is of how far behind something its shadow is. */
    public static final float SHADED = 4f;

    /** Half the floor, and where its wall stands. */
    public static final float FLOOR_X = 13f;
    public static final float FLOOR_Z = 7.7f;
    public static final float WALL_Z = -7.4f;
    public static final float WALL_HIGH = 9.18f;

    /** From where the lamp lights the field: higher than it is, or whoever stands would throw a shadow over half of it. */
    public static final Vector3fc LAMP = new Vector3f(-11.2f, 8f, 3f);
    /** Where it burns. */
    public static final Vector3fc BULB = new Vector3f(-11.2f, 3.5f, 3f);
    public static final Vector3fc MOON = new Vector3f(0.30f, 0.55f, -0.78f).normalize();
    /** Where the tree's candles, the mice's front door and the lantern beside it glow. */
    public static final Vector3fc TREE = new Vector3f(10.6f, 3.2f, -4.7f);
    public static final Vector3fc DOOR = new Vector3f(6.5f, 0.45f, -6.7f);

    /**
     * What stands in the room, its middle on the floor.
     *
     * @param turn degrees to the left; at 0 its front is away from who stands before the board
     */
    public record Place(String what, float x, float y, float z, float turn, float size) {}

    /** The same places are in {@code tools/ai_playground/tabletop/light.py}, which works out how the light falls round them. */
    public static final List<Place> ROOM = room();

    private static List<Place> room() {
        List<Place> all = new ArrayList<>(List.of(
                new Place("teddy", -10.9f, 0f, -5.4f, -135f, 1f),
                new Place("chest", -11.0f, 0f, -1.4f, -90f, 1f),
                new Place("lamp", -11.2f, 0f, 3.0f, 180f, 1f),
                new Place("tree", 10.6f, 0f, -4.7f, 0f, 0.86f),
                new Place("gifts", 11.2f, 0f, -2.3f, 195f, 1f),
                new Place("cushion", 11.1f, 0f, 1.9f, 0f, 1f),
                new Place("yarn", 10.1f, 0f, 5.1f, 180f, 1f),
                new Place("window", -1.3f, 0f, WALL_Z, 180f, 1f),
                new Place("pictures", 5.5f, 3.1f, WALL_Z, 180f, 1f),
                new Place("block", -10.5f, 0f, 6.0f, 200f, 0.9f)));
        for (int i = 0; i < 10; i++) {
            float x = -11.7f + 2.6f * i;
            all.add(new Place(i == 7 ? "burrow" : "skirting", x, 0f, WALL_Z, 180f, 1f));
            for (int j = 0; j < 3; j++) {
                all.add(new Place("papered", x, 1.38f + 2.6f * j, WALL_Z, 180f, 1f));
            }
        }
        return List.copyOf(all);
    }

    /** Where the cat sleeps, and how it lies. */
    public static final Place CAT = new Place("cat", 11.1f, 0f, 1.9f, 180f, 1f);

    /** The rails run round the field: half as wide and as deep as this, with corners of one block. */
    public static final float TRACK_X = 8.7f;
    public static final float TRACK_Z = 6.6f;

    private NurseryLook() {}

    /** Every model the room is made of. */
    public static List<String> models() {
        List<String> all = new ArrayList<>(List.of("floorboards", "rug", "rails", "bend", "engine", "wagon"));
        ROOM.stream().map(Place::what).distinct().filter(name -> !name.equals("block")).forEach(all::add);
        return all;
    }
}
