package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.List;

/**
 * What came of thinking about a position.
 *
 * @param move the move to play
 * @param score how good the position is after it for the side playing it, in centipawns: 100 is about a pawn ahead.
 *     Near {@link #MATE} it is a forced mate instead, see {@link #mateIn}
 * @param depth how many moves ahead was looked, each side's counted; 0 for a move from the opening book
 * @param line the moves expected from here, the chosen one first
 * @param nodes how many positions were looked at
 * @param millis how long it took
 * @param fromBook whether it is a known opening move, played without looking
 */
public record Thought(Move move, int score, int depth, List<Move> line, long nodes, long millis, boolean fromBook) {

    /** The score of having mated; one that is n plies off scores n less. */
    public static final int MATE = Search.MATE;

    public Thought {
        line = List.copyOf(line);
    }

    /** Whether one of the sides can force mate from here. */
    public boolean seesMate() {
        return Math.abs(score) >= Search.MATE_IN_SIGHT;
    }

    /**
     * How many of the mating side's moves the forced mate takes, the chosen one included: positive when the side
     * playing it mates, negative when it is mated, 0 when neither is seen.
     */
    public int mateIn() {
        if (!seesMate()) {
            return 0;
        }
        return score > 0 ? (MATE - score + 1) / 2 : -(MATE + score) / 2;
    }
}
