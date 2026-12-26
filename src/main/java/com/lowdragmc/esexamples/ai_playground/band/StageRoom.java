package com.lowdragmc.esexamples.ai_playground.band;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * Where everything is on the stage, in blocks. Places are written as one sees the stage from the raft before it: so far to
 * the right, so far behind the raft's end of the shell, so high; {@link #at} turns that into the prefab's axes. The models
 * are made to the same numbers by {@code tools/ai_playground/band/stage.py} and {@code tools/ai_playground/band/crowd.py}.
 */
public final class StageRoom {

    public static final ResourceLocation STAGE = BandExample.id("stage");
    /** What a client adds to the stage by itself: the crowd, the strings and their notes, the night, the lamps' beams. */
    public static final ResourceLocation CRITTERS = BandExample.id("critters");
    public static final ResourceLocation STRINGS = BandExample.id("strings");
    public static final ResourceLocation NIGHT = BandExample.id("night");
    public static final ResourceLocation SHOW = BandExample.id("show");
    /** The words over the snail. */
    public static final String SIGN = BandExample.NS + ":sign";

    /** The middle of the shell's hinge, and how far its lid turns from shut to open, in degrees. */
    public static final Vector3f HINGE = at(0f, 11.7f, 1.03f);
    public static final float OPENS = 68f;
    /** The lid's radius on the deck. */
    public static final float ROUND = 5.2f;
    public static final float DECK = 0.98f;
    public static final float RISER = 1.95f;
    public static final float SOAP_BOX = 1.54f;
    /** The middle of the swamp, and how far it goes. */
    public static final Vector3f POND = at(0f, 3.4f, 0f);
    public static final float POND_WIDE = 13f;
    /** The raft before the stage, for who plays and who dances. */
    public static final Vector3f RAFT = at(0f, -3f, 0.165f);
    public static final float RAFT_WIDE = 2.62f;

    /** The snail with the gramophone. */
    public static final Vector3f SNAIL = at(2.35f, -1.55f, 0.20f);
    public static final float SNAIL_YAW = -30f;
    /** The middle of its box, the record on it, and the mouth of its horn. */
    public static final Vector3f SNAIL_MIDDLE = at(2.35f, -1.6f, 0.62f);
    public static final Vector3f RECORD = at(2.34f, -1.567f, 0.727f);
    public static final Vector3f HORN = at(2.30f, -1.75f, 1.25f);

    /** Where the lamps' heads are, on the left and then on the right, from the front to the back. */
    public static final List<Vector3f> HEADS = List.of(
            at(-5.15f, 2.30f, 3.60f), at(-5.95f, 4.40f, 4.90f), at(-5.70f, 6.80f, 6.30f),
            at(5.15f, 2.30f, 3.60f), at(5.95f, 4.40f, 4.90f), at(5.70f, 6.80f, 6.30f));

    /** The strings of light run from {@link #FAR} to {@link #NEAR}, and a note is due over {@link #STRIKE}. */
    public static final float NEAR = -4.45f;
    public static final float FAR = 1.32f;
    public static final float STRIKE = -3.62f;
    /** From one string to the next. */
    public static final float LANE = 0.58f;

    /** Where a mirrored ball hangs for the songs one dances to. */
    public static final Vector3f MIRRORS = at(0f, 5.4f, 5.6f);

    private StageRoom() {}

    /** The place so far to the {@code right}, so {@code deep} into the stage and so {@code high}. */
    public static Vector3f at(float right, float deep, float high) {
        return new Vector3f(-right, high, deep);
    }

    /** How high the strings are over a depth. */
    public static float road(float deep) {
        float t = (deep - NEAR) / (FAR - NEAR);
        return 1.02f + 0.16f * t * t;
    }

    /** The place on string {@code lane}, from 0 on the left. */
    public static Vector3f string(int lane, float deep, float over) {
        return at((lane - 1.5f) * LANE, deep, road(deep) + over);
    }
}
