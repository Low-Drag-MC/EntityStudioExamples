package com.lowdragmc.esexamples.ai_playground.claw;

import java.util.List;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The names the materials of the arcade and the code that lights it have to agree on. */
public final class ClawLook {

    /** What the shaders read, a row of four numbers each ({@code client.Glow}). Places are in the arcade's own axes. */
    public enum Row {
        /** Where the ground under the machine's middle is in the level; 1 in the last says that somebody writes this. */
        WHERE,
        /** The cosine and sine of how it is turned; seconds; how long an exposure is. */
        TURN,
        /** The colours of the lamps that burn together: those of the front and the ceiling, in the machine, its name. */
        WARM,
        INSIDE,
        NAME,
        /** The shelf's, and those by the left wall. */
        SHELF,
        LEFT,
        /** How bright the tubes of each kind are: the word, its frame, the yellow claw, the planet. */
        TUBES,
        /** The bolt, the shelf's strips, the cabinets' screens; and which of their pictures is on. */
        TUBES_TOO,
        /** The colour of the word, which is another when something happens, and of the small lamps. */
        WORD,
        LAMPS,
        /** The small lamps: how far they have run; from in turns, 0, to one after the other, 1; how much they all flash. */
        RUN,
        /** Where Clutch's head is, and how wide its shadow; nothing for none. */
        HEAD,
        /** The ring where it would come down. */
        RING;

        /** How many there are. */
        public static final int COUNT = values().length;
    }

    /** A block's side in the picture of the light that is about, {@code tools/ai_playground/claw/build.py} has the same numbers. */
    public record Grid(Vector3fc low, int x, int y, int z, Vector3fc step, int column) {}

    public static final Grid ROOM = new Grid(new Vector3f(-3.9f, 0.10f, -1.5f), 20, 12, 11, new Vector3f(7.8f / 19f, 0.40f, 0.40f), 0);
    public static final Grid MACHINE = new Grid(new Vector3f(-0.80f, 1.12f, -0.80f), 11, 12, 11, new Vector3f(0.16f, 2f / 11f, 0.16f), 120);
    public static final int PROBES_WIDE = 192;
    public static final int PROBES_HIGH = 132;

    /** How far the map of the heap reaches from the machine's middle, and how many places it has. */
    public static final float HEAP_HALF = 0.92f;
    public static final int HEAP_PLACES = 64;

    /** The parameters of the materials. */
    public static final String BOARD = "Board";
    public static final String HEAP = "Heap";
    public static final String LEAN = "Lean";
    public static final String STUFF = "Stuff";
    public static final String FALLS = "Falls";
    public static final String SKY = "Sky";
    public static final String PROBES = "Probes";
    public static final String AROUND = "Around";
    public static final String AROUND_IN = "AroundInside";
    public static final String BLURS = "Blurs";
    public static final String IS_FLOOR = "IsFloor";
    /** What a thing's own light is dyed, and how strong it is; each mesh has its own. */
    public static final String DYE = "Dye";
    /** Where {@link #DYE} begins in a mesh's own data. */
    public static final int DYE_AT = 0;

    /** What stands still, in the sets it was baked in. */
    public static final List<String> SETS = List.of("machine", "cage", "booth", "shop", "cabinets");

    private ClawLook() {}
}
