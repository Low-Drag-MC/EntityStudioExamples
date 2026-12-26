package com.lowdragmc.esexamples.ai_playground.chess.rules;

/**
 * How well an {@link Opponent} plays.
 *
 * <p>The weak ones do not play at random. They look less far ahead, now and then make a move without thinking of the
 * answer to it, and are content with a move that is nearly the best they see: the three ways people lose games.
 */
public enum Level {
    /** Takes what is offered and does not see what it leaves hanging elsewhere. */
    BEGINNER(1, 1_000, 14, 2, 0.30, 110, 60),
    /** Thinks of the answer and of the move after it, but still overlooks threats. */
    CASUAL(3, 1_000, 14, 4, 0.20, 70, 35),
    /** Rarely gives a piece away and finds short combinations. */
    CLUB(4, 1_500, 16, 8, 0.03, 35, 18),
    /** Makes no simple mistakes, only small ones. */
    EXPERT(7, 2_000, 18, 14, 0, 25, 14),
    /** The best it can in the time it has. */
    MASTER(SearchLimits.MAX_DEPTH, 2_500, 20, 40, 0, 0, 0);

    private final SearchLimits limits;
    /** The size of its transposition table, as a power of two. */
    final int tableLog2;
    /** How many moves into the game, both sides' counted, it still plays from the opening book. */
    final int bookMoves;
    /** How often it moves without a thought for the answer, as a share of its moves. */
    final double oversight;
    /** How far below the best move it sees one may be that it still plays, in centipawns. */
    final int margin;
    /** By how many centipawns a move has to be worse to be played about a third as often. */
    final int looseness;

    Level(int depth, long millis, int tableLog2, int bookMoves, double oversight, int margin, int looseness) {
        limits = new SearchLimits(depth, Long.MAX_VALUE, millis);
        this.tableLog2 = tableLog2;
        this.bookMoves = bookMoves;
        this.oversight = oversight;
        this.margin = margin;
        this.looseness = looseness;
    }

    /** 1 for the weakest to 5 for the strongest. */
    public int number() {
        return ordinal() + 1;
    }

    public static Level ofNumber(int number) {
        if (number < 1 || number > values().length) {
            throw new IllegalArgumentException("levels go from 1 to " + values().length + ", not " + number);
        }
        return values()[number - 1];
    }

    /** How long it thinks. All but the strongest reach their depth well before their time is up. */
    public SearchLimits limits() {
        return limits;
    }
}
