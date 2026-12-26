package com.lowdragmc.esexamples.ai_playground.chess.rules;

/** The two players' colours. */
public enum Side {
    WHITE,
    BLACK;

    public Side other() {
        return this == WHITE ? BLACK : WHITE;
    }

    /** Which way this side's pawns walk along the ranks: 1 or -1. */
    public int forward() {
        return this == WHITE ? 1 : -1;
    }

    /** The rank its king starts on: 0 for White, 7 for Black. */
    public int homeRank() {
        return this == WHITE ? 0 : 7;
    }

    /** The letter a FEN writes for the side to move. */
    public char letter() {
        return this == WHITE ? 'w' : 'b';
    }
}
