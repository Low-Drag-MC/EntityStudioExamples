package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The names and numbers the prefabs and the code have to agree on. Who makes another model keeps the names of the
 * objects here, and is free in everything else.
 */
public final class Parts {

    /** What is seen of a body: turned and moved by its looks, never by the game. */
    public static final String LOOK = "look";
    /** The mesh in a look that is coloured as it runs: by its material's {@code Tint} when it only shines, else by its {@code Dye}. */
    public static final String GLOW = "glow";
    /** The breath of light round what glows. */
    public static final String HALO = "halo";
    /** {@code panel_0} and on, in the order of {@link com.lowdragmc.esexamples.ai_playground.gravity.rules.Room#PANELS}. */
    public static final String PANEL = "panel_";
    /** Where a gun shoots from. */
    public static final String MUZZLE = "muzzle";

    /** What is seen of the room from within it, and from without. */
    public static final String INSIDE = "inside";
    public static final String OUTSIDE = "outside";
    /** {@code lantern_0} to {@code lantern_7}, in the order of {@link #HOOKS}; each hangs from its origin, down its −Y. */
    public static final String LANTERN = "lantern_";
    /** {@code cord_0} and on: one block along −Z, to be drawn out from the hook to the lantern. */
    public static final String CORD = "cord_";
    /** In a lantern, the light. */
    public static final String GLOBE = "globe";

    /** In the hand of who has the gun: what of it moves. */
    public static final String DRUM = "drum";
    public static final String SPOOL = "spool";
    public static final String WOUND = "wound";
    /** {@code stick_l} and {@code stick_r}. */
    public static final String STICK = "stick_";

    /** What the player's arms are told: where the hands go, as their rig has it, and how much of them does. */
    public static final String RIGHT_HAND = "RightHand";
    public static final String LEFT_HAND = "LeftHand";
    public static final String AIMS = "Aims";

    /** In a shard, how far it reaches from its middle each way, as a place. */
    public static final String HALF = "half";

    /** A ball of light one block across, and the breath of light round it. */
    public static final ResourceLocation BALL = GravityExample.id("fx_ball");
    /** The gold thread, one block along −Z from its origin and as thick as its scale says. */
    public static final ResourceLocation THREAD = GravityExample.id("fx_thread");

    public static final String HUD = "es_examples_gravity:hud";

    /** Blocks/s. */
    public static final float PLAYER_SPEED = 7.2f;
    /** Blocks/s off the ground: a jump of 1.7 blocks. */
    public static final float PLAYER_JUMP = 10.5f;

    /** From a hook to its lantern. */
    public static final float CORD_LENGTH = 2.6f;
    /** How far a hook is off each of the three sides it is at. */
    private static final float HOOK = 1.15f;
    /** How much larger the lanterns hang than they were made. */
    public static final float LANTERN_SIZE = 3f;

    private Parts() {}

    /** Where the lanterns are tied, in the room's axes: one in each corner. */
    public static final List<Vector3fc> HOOKS = hooks();

    private static List<Vector3fc> hooks() {
        List<Vector3fc> hooks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Vector3f in = inward(i);
            hooks.add(new Vector3f(Room.HALF, Room.HEIGHT / 2, Room.HALF).mul(in).negate().add(Room.MIDDLE).add(in.mul(HOOK)));
        }
        return List.copyOf(hooks);
    }

    /** From corner {@code number} into the room, one block along every axis. */
    public static Vector3f inward(int number) {
        return new Vector3f((number & 1) == 0 ? 1f : -1f, (number & 2) == 0 ? -1f : 1f, (number & 4) == 0 ? 1f : -1f);
    }

    /** The colour of the light of a side's panels, and of all that has to do with it on the screen. */
    public static int colour(Side side) {
        return switch (side) {
            case FLOOR -> 0x4A8CF5;
            case CEILING -> 0xFF9436;
            case NORTH -> 0xF2485C;
            case SOUTH -> 0x5CD8A0;
            case WEST -> 0xB088F8;
            case EAST -> 0xFFD044;
        };
    }

    /** What the tiles of a side are glazed with. */
    public static int glaze(Side side) {
        return switch (side) {
            case FLOOR -> 0x3F78D8;
            case CEILING -> 0xF08A30;
            case NORTH -> 0xC22A3C;
            case SOUTH -> 0x5FBF95;
            case WEST -> 0x9A78DC;
            case EAST -> 0xF2C23A;
        };
    }

    /** What is painted under it. */
    public static int ink(Side side) {
        return switch (side) {
            case FLOOR -> 0x0B2170;
            case CEILING -> 0x8A2E08;
            case NORTH -> 0x4E0712;
            case SOUTH -> 0x12523C;
            case WEST -> 0x35186E;
            case EAST -> 0x8A4A06;
        };
    }

    /** What its panels are enamelled with. */
    public static int enamel(Side side) {
        return switch (side) {
            case FLOOR -> 0x0E2F86;
            case CEILING -> 0xA84208;
            case NORTH -> 0x7A0E1E;
            case SOUTH -> 0x14684A;
            case WEST -> 0x4A2494;
            case EAST -> 0xA06A08;
        };
    }
}
