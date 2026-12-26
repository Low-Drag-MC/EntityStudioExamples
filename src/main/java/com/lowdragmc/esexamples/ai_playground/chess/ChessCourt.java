package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where things are on the board and round it, in blocks from its middle, as its model was made ({@code tools/ai_playground/chess/court.py}).
 * White sits at +z and looks towards -z, the a-file at its left.
 */
public final class ChessCourt {

    public static final ResourceLocation BOARD = ChessExample.id("board");

    /** One square's width. */
    public static final float SQUARE = 2f;
    /** How high the squares are, the stair round them, and the floor round that. */
    public static final float TOP = 0.50f;
    public static final float STEP = 0.25f;
    public static final float FLOOR = 0.06f;
    /** Half the board's width with its rim, and with its stair. */
    public static final float RIM = 9.30f;
    public static final float STAIR = 10.40f;
    /** How far the floor reaches. */
    public static final float RADIUS = 16f;
    /** How far along both axes the fires on the rim's corners stand. */
    public static final float BRAZIER = 8.665f;
    /** How far behind the middle a player's throne stands. */
    public static final float THRONE = 13.4f;

    private static final float COLUMNS_AT = 14.2f;
    private static final int[] COLUMNS = {24, 52, 128, 156};

    private ChessCourt() {}

    /** The middle of {@code square}, on the board. */
    public static Vector3f middle(Square square) {
        return new Vector3f((square.file() - 3.5f) * SQUARE, TOP, (3.5f - square.rank()) * SQUARE);
    }

    /** The square over which {@code (x, z)} is, or null beside the board. */
    @Nullable
    public static Square squareAt(double x, double z) {
        int file = (int) Math.floor(x / SQUARE + 4);
        int rank = (int) Math.floor(4 - z / SQUARE);
        return Square.onBoard(file, rank) ? new Square(file, rank) : null;
    }

    /** The feet of the columns in {@code side}'s half. */
    public static List<Vector3f> columns(Side side) {
        List<Vector3f> feet = new ArrayList<>();
        for (int degrees : COLUMNS) {
            double angle = Math.toRadians(degrees);
            float z = (float) (COLUMNS_AT * Math.sin(angle));
            feet.add(new Vector3f((float) (COLUMNS_AT * Math.cos(angle)), 0f, side == Side.WHITE ? z : -z));
        }
        return feet;
    }
}
