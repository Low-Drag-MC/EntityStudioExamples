package com.lowdragmc.esexamples.ai_playground.chess.rules;

import org.jetbrains.annotations.Nullable;

/**
 * A legal move with everything needed to stage it without looking at the board: who goes where, who dies and where they
 * stood, and what the move does to the enemy king. Positions make these ({@link Position#legalMoves}).
 *
 * @param piece who moves; still a pawn when it promotes
 * @param captured who is taken, or null
 * @param capturedAt where the taken piece stood, or null: {@link #to}, except en passant, where it is the square the
 *     pawn passed over it to
 * @param promotion what a pawn reaching the last rank becomes, or null
 * @param rookFrom where the rook stands that castles along, or null
 * @param rookTo where that rook goes, or null
 * @param check whether it leaves the enemy king attacked; true for mate too
 * @param mate whether it is checkmate
 */
public record Move(
        Square from,
        Square to,
        Piece piece,
        @Nullable Piece captured,
        @Nullable Square capturedAt,
        @Nullable PieceType promotion,
        @Nullable Square rookFrom,
        @Nullable Square rookTo,
        boolean check,
        boolean mate) {

    public Side side() {
        return piece.side();
    }

    public boolean isCapture() {
        return captured != null;
    }

    public boolean isEnPassant() {
        return capturedAt != null && !capturedAt.equals(to);
    }

    public boolean isPromotion() {
        return promotion != null;
    }

    public boolean isCastling() {
        return rookFrom != null;
    }

    /** Whether it castles with the h-file's rook. */
    public boolean isKingSideCastling() {
        return isCastling() && to.file() == 6;
    }

    /** What stands on {@link #to} afterwards. */
    public Piece arrives() {
        return promotion == null ? piece : Piece.of(side(), promotion);
    }

    /** Coordinate notation: "e2e4", "e7e8q", and the king's own move, "e1g1", for castling. */
    public String coordinates() {
        String squares = from.toString() + to;
        return promotion == null ? squares : squares + Character.toLowerCase(promotion.letter());
    }

    /** Its {@link #coordinates}. */
    @Override
    public String toString() {
        return coordinates();
    }
}
