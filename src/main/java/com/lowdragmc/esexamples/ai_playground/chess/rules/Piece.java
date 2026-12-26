package com.lowdragmc.esexamples.ai_playground.chess.rules;

import org.jetbrains.annotations.Nullable;

/** A kind of piece in one side's colour. Which of two rooks it is, only its square says. */
public enum Piece {
    // Board and its tables count on this order: White's six then Black's, each in PieceType's order.
    WHITE_PAWN,
    WHITE_KNIGHT,
    WHITE_BISHOP,
    WHITE_ROOK,
    WHITE_QUEEN,
    WHITE_KING,
    BLACK_PAWN,
    BLACK_KNIGHT,
    BLACK_BISHOP,
    BLACK_ROOK,
    BLACK_QUEEN,
    BLACK_KING;

    private static final Piece[] VALUES = values();

    public static Piece of(Side side, PieceType type) {
        return VALUES[side.ordinal() * 6 + type.ordinal()];
    }

    public Side side() {
        return ordinal() < 6 ? Side.WHITE : Side.BLACK;
    }

    public PieceType type() {
        return PieceType.at(ordinal() % 6);
    }

    /** Its letter in a FEN: upper case for White, lower case for Black. */
    public char letter() {
        char letter = type().letter();
        return side() == Side.WHITE ? letter : Character.toLowerCase(letter);
    }

    /** The piece a FEN writes with this letter, or null. */
    public static @Nullable Piece byLetter(char letter) {
        PieceType type = PieceType.byLetter(letter);
        return type == null ? null : of(Character.isUpperCase(letter) ? Side.WHITE : Side.BLACK, type);
    }

    static @Nullable Piece at(int code) {
        return code == Board.EMPTY ? null : VALUES[code];
    }
}
