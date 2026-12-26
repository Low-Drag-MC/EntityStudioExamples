package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** The names the prefabs and the code have to agree on. Whatever else a prefab holds is its own affair. */
public final class Parts {

    // ---- prefabs a client puts up by itself

    public static final ResourceLocation BOAT = FishingExample.id("boat");
    public static final ResourceLocation OLD_ONE = FishingExample.id("old_one");
    public static final ResourceLocation CORK = FishingExample.id("cork");
    /** One piece of a line: a block long, from its origin along −z. */
    public static final ResourceLocation LINE = FishingExample.id("line");
    public static final ResourceLocation MESSAGE = FishingExample.id("message");
    public static final ResourceLocation ROD = FishingExample.id("rod");

    public static ResourceLocation fish(Kind kind) {
        return FishingExample.id("fish_" + kind.id());
    }

    public static ResourceLocation lure(LureKind kind) {
        return FishingExample.id("lure_" + kind.name().toLowerCase(java.util.Locale.ROOT));
    }

    // ---- objects in them

    /** In the bottle: the night, seen from within only; what there is of the sea, seen from outside only; the light of the Old One's lamp. */
    public static final String SKY = "sky";
    public static final String DEPTH = "depth";
    public static final String BEAM = "beam";
    /** What falls about the eye in the storm: its middle is wherever the eye is. */
    public static final String RAIN = "rain";
    public static final String WATER = "water";
    public static final String GLASS = "glass";
    /** In the boat: the oars, turned about their own origin, to the side of +x and of −x. */
    public static final String OAR = "oar_";
    /** The planks that break: 0 to 2. */
    public static final String PLANK = "plank_";
    /** The rod's pieces, one in the other from the grip to the tip; the line leaves from the last one's end. */
    public static final String ROD_PIECE = "rod_";
    public static final int ROD_PIECES = 8;
    public static final String TIP = "tip";
    public static final String REEL = "reel";

    // ---- bones and clips of a fish

    public static final String SPINE = "spine_";

    public static final String SLOT = "DefaultSlot";

    /** A move of a fish, played over its swimming. */
    public static String montage(String fish, String clip) {
        return "file(./ldlib2/assets/" + FishingExample.NS + "/anim/" + fish + "_" + clip + ".es_montage.nbt)";
    }

    // ---- where hands go, blocks, in the places of what they hold

    /** On the oar to the side of +x, off what it turns about; the other one's is its mirror image. */
    public static final Vector3f OAR_GRIP = new Vector3f(-0.52f, 0.09f, 0f);
    /** The middle of its blade. */
    public static final Vector3f OAR_BLADE = new Vector3f(1.50f, -0.27f, 0f);
    /** On the rod: the right hand behind the reel, the left one before it, or at the reel's knob, which goes round with it. */
    public static final Vector3f ROD_GRIP = new Vector3f(0f, 0f, 0.08f);
    public static final Vector3f ROD_FORE = new Vector3f(0f, 0f, -0.14f);
    public static final Vector3f REEL_KNOB = new Vector3f(-0.050f, 0.044f, 0f);

    // ---- the arms of who holds them: the variables of their blueprint, in the places of the body

    public static final String ARMS_BLUEPRINT = "file(./ldlib2/assets/" + FishingExample.NS + "/anim/arms.es_abp.nbt)";
    public static final String HAND = "Hand_";
    public static final String ELBOW = "Elbow_";
    /** How much the arms are told where to go, 0 to 1; and the legs. */
    public static final String HOLDS = "Holds";
    public static final String FOOT = "Foot_";
    public static final String SITS = "Sits";
    /** How far the chest is turned, in halves, and the head against it: degrees. */
    public static final String CHEST = "Chest";
    public static final String HEAD = "Head";

    // ---- interface

    public static final String HUD = "es_examples_fishing:hud";

    private Parts() {}
}
