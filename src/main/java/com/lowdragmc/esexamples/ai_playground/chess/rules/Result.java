package com.lowdragmc.esexamples.ai_playground.chess.rules;

import org.jetbrains.annotations.Nullable;

/**
 * How a game stands: still going, or over and why.
 *
 * @param reason what ended it, or null while it goes on
 */
public record Result(Outcome outcome, @Nullable Reason reason) {

    public static final Result ONGOING = new Result(Outcome.ONGOING, null);

    public enum Outcome {
        ONGOING,
        WHITE_WINS,
        BLACK_WINS,
        DRAW
    }

    public enum Reason {
        CHECKMATE,
        RESIGNATION,
        /** The side to move is not in check and has no move. */
        STALEMATE,
        /** Neither side has enough left to mate with. */
        INSUFFICIENT_MATERIAL,
        /** A player claimed a draw after fifty moves each without a pawn move or a capture. */
        FIFTY_MOVES,
        /** Seventy-five such moves each: a draw nobody has to claim. */
        SEVENTY_FIVE_MOVES,
        /** A player claimed a draw as the position stood for the third time. */
        THREEFOLD_REPETITION,
        /** It stood for the fifth time: a draw nobody has to claim. */
        FIVEFOLD_REPETITION,
        AGREEMENT
    }

    static Result win(Side winner, Reason reason) {
        return new Result(winner == Side.WHITE ? Outcome.WHITE_WINS : Outcome.BLACK_WINS, reason);
    }

    static Result draw(Reason reason) {
        return new Result(Outcome.DRAW, reason);
    }

    public boolean isOver() {
        return outcome != Outcome.ONGOING;
    }

    public boolean isDraw() {
        return outcome == Outcome.DRAW;
    }

    /** Who won, or null. */
    public @Nullable Side winner() {
        return switch (outcome) {
            case WHITE_WINS -> Side.WHITE;
            case BLACK_WINS -> Side.BLACK;
            case ONGOING, DRAW -> null;
        };
    }

    /** As a score sheet writes it: "1-0", "0-1", "1/2-1/2", or "*" while the game goes on. */
    public String score() {
        return switch (outcome) {
            case WHITE_WINS -> "1-0";
            case BLACK_WINS -> "0-1";
            case DRAW -> "1/2-1/2";
            case ONGOING -> "*";
        };
    }
}
