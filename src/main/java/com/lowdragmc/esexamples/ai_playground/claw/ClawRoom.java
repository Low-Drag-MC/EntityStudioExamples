package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Where everything in the arcade is, and what its files are called. Blocks from the ground under the machine's middle: x to
 * the right of who plays, y up, z towards them. The models are made to the same numbers.
 */
public final class ClawRoom {

    public static final ResourceLocation ARCADE = ClawExample.id("arcade");
    /** The claw, its carriage and its cable. */
    public static final ResourceLocation CLUTCH = ClawExample.id("clutch");
    /** What a guest has on the screen. */
    public static final ResourceLocation GUEST = ClawExample.id("guest");
    /** What one wears while one carries a toy, and as what. */
    public static final ResourceLocation ARMS = ClawExample.id("arms");
    public static final String ARMS_MOUNT = "es_examples_claw_arms";
    /** Its layer's variables: where each hand goes, in the frame of the player's body, and how surely, 0 to 1. */
    public static final String RIGHT_HAND = "RightHand";
    public static final String LEFT_HAND = "LeftHand";
    public static final String HOLDS = "Holds";
    /** Interfaces: a guest's, and the words of the sign. */
    public static final ResourceLocation HUD = ClawExample.id("hud");
    public static final ResourceLocation SIGN = ClawExample.id("sign");

    /** The objects of the arcade's prefab that move, by name. */
    public static final String LEVER = "lever";
    public static final String BUTTON = "button";
    public static final String FLAP = "flap";
    public static final String TURNTABLE = "turntable";
    public static final String SIGN_WORDS = "Sign";
    public static final String SIGN_LIGHT = "SignLight";

    /** Those of the claw's. */
    public static final String CARRIAGE = "carriage";
    public static final String BRIDGE = "bridge";
    public static final String CABLE = "cable";
    public static final String HEAD = "head";
    public static final String FINGER = "finger_";
    public static final String EYE = "eye_";
    public static final String LID = "lid_";
    public static final String LANDING = "landing";
    public static final String CHEEKS = "cheeks";
    public static final String EARS = "ears";
    public static final String MOUTH = "mouth";
    public static final String LAMP = "Lamp";

    /** The floor's top. */
    public static final float GROUND = 0.06f;
    /** From the ground to the zero of the machine's own space. */
    public static final Vector3fc HEAP = new Vector3f(0f, Machine.FLOOR, 0f);
    /** Where one stands to play, and how near one must be. */
    public static final Vector3fc DESK = new Vector3f(0f, GROUND, 1.75f);
    public static final float AT_DESK = 3.2f;
    /** The flap's middle, out of which what is won slides. */
    public static final Vector3fc CHUTE = new Vector3f(Machine.HOME_X, 0.55f, 0.95f);
    public static final Vector3fc CHANGER = new Vector3f(-2.6f, 0.95f, -0.95f);
    /** The middle of the shelf. */
    public static final Vector3fc SHELF = new Vector3f(2.6f, 1.6f, -1.2f);
    public static final Vector3fc SIGN_AT = new Vector3f(0f, 4.05f, 0.46f);
    /** The dark panel over the glass, on which words run, and how many small lamps to a block it has. */
    public static final Vector3fc PANEL_AT = new Vector3f(0f, 3.36f, 1.041f);
    public static final int PANEL_WIDE = 172;
    public static final int PANEL_HIGH = 24;
    public static final float PANEL_FINE = 100f;
    /** Where the levers' feet are. */
    public static final Vector3fc LEVER_AT = new Vector3f(-0.15f, 1.03f, 1.12f);
    public static final Vector3fc BUTTON_AT = new Vector3f(0.2f, 1.03f, 1.12f);
    public static final Vector3fc FLAP_AT = new Vector3f(Machine.HOME_X, 0.82f, 0.955f);
    /** How far one reaches for any of them. */
    public static final float REACHES = 4.5f;

    /** Where the feet of each kind are on the shelf, by its number in the table. The Big One stands above all. */
    private static final List<Vector3fc> SHELVES = List.of(
            new Vector3f(1.85f, 0.77f, -1.3f), new Vector3f(2.35f, 0.77f, -1.3f), new Vector3f(2.85f, 0.77f, -1.3f),
            new Vector3f(3.35f, 0.77f, -1.3f), new Vector3f(2.0f, 1.47f, -1.3f), new Vector3f(2.6f, 1.47f, -1.3f),
            new Vector3f(3.2f, 1.47f, -1.3f), new Vector3f(2.6f, 2.17f, -1.3f));

    private ClawRoom() {}

    public static Vector3fc shelf(ToyKind kind) {
        return SHELVES.get(kind.index());
    }

    /** The model of a toy, on bones called like its parts. */
    public static ResourceLocation toy(ToyKind kind) {
        return ClawExample.id("toy_" + kind.id());
    }

    /** The toy as a thing of the level: its body and who has it. */
    public static ResourceLocation prize(ToyKind kind) {
        return ClawExample.id("prize_" + kind.id());
    }
}
