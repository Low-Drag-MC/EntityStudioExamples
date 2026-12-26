package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Layout;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** The board as a thing in the world: how its model stands to the floor of the rules, whose corner is their beginning. */
public final class FloorPlan {

    public static final ResourceLocation BOARD = TabletopExample.id("board");

    /** Blocks along the floor's edges. */
    public static final float WIDE = 16f;
    public static final float DEEP = 12f;
    /** How high the floor lies over the board's foot. */
    public static final float TOP = 0.5f;
    /** The one map there is. */
    public static final Layout LAYOUT = Layout.NURSERY;

    private FloorPlan() {}

    /** A place of the rules, seen from the middle of the board's foot; {@code high} blocks over the floor. */
    public static Vector3f at(float x, float z, float high) {
        return new Vector3f(x - WIDE / 2, TOP + high, z - DEEP / 2);
    }

    public static float ruleX(float x) {
        return x + WIDE / 2;
    }

    public static float ruleZ(float z) {
        return z + DEEP / 2;
    }
}
