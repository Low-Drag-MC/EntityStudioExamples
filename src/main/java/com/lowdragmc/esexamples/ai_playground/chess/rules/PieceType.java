package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/** The six kinds of piece, weakest first. */
public enum PieceType {
    PAWN('P'),
    KNIGHT('N'),
    BISHOP('B'),
    ROOK('R'),
    QUEEN('Q'),
    KING('K');

    /** What a pawn may become, in the order to offer them. */
    public static final List<PieceType> PROMOTIONS = List.of(QUEEN, ROOK, BISHOP, KNIGHT);

    private static final PieceType[] VALUES = values();

    private final char letter;

    PieceType(char letter) {
        this.letter = letter;
    }

    /** The upper-case letter it has in FEN and move text. */
    public char letter() {
        return letter;
    }

    /** The kind with this letter in either case, or null. */
    public static @Nullable PieceType byLetter(char letter) {
        char upper = Character.toUpperCase(letter);
        for (PieceType type : VALUES) {
            if (type.letter == upper) {
                return type;
            }
        }
        return null;
    }

    static PieceType at(int ordinal) {
        return VALUES[ordinal];
    }
}
