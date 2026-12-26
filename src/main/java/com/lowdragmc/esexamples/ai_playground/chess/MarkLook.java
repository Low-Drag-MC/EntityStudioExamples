package com.lowdragmc.esexamples.ai_playground.chess;

import net.minecraft.resources.ResourceLocation;

/** The light laid over a square, and what its material can be told. */
public final class MarkLook {

    public static final ResourceLocation PREFAB = ChessExample.id("mark");

    /** Which figure it is, a {@link Kind} by its ordinal. */
    public static final String FIGURE = "Figure";
    public static final String COLOUR = "Colour";
    /** 0 is gone, 1 is all there. */
    public static final String SHOWN = "Shown";

    public enum Kind {
        /** Under the pointer. */
        HOVER,
        /** The picked piece's square. */
        PICKED,
        /** Where it may go, and where it may strike. */
        GO,
        STRIKE,
        /** The squares of the last move. */
        LAST,
        /** The king who is attacked. */
        CHECK
    }

    private MarkLook() {}
}
