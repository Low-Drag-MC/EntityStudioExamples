package com.lowdragmc.esexamples.ai_playground.chess.rules;

/**
 * How long to think about a move: until the first of these is reached.
 *
 * @param depth how many moves ahead to look, each side's counted; captures and checks are followed further
 * @param nodes how many positions to look at. Unlike the time, this gives the same move on any machine
 * @param millis how long to take
 */
public record SearchLimits(int depth, long nodes, long millis) {

    /** Deeper than any search gets. */
    public static final int MAX_DEPTH = 64;

    public static final SearchLimits NONE = new SearchLimits(MAX_DEPTH, Long.MAX_VALUE, Long.MAX_VALUE);

    public SearchLimits {
        if (depth < 1 || nodes < 1 || millis < 0) {
            throw new IllegalArgumentException("no search fits in depth " + depth + ", " + nodes + " nodes, " + millis
                    + " ms");
        }
        depth = Math.min(depth, MAX_DEPTH);
    }

    public static SearchLimits depth(int depth) {
        return NONE.withDepth(depth);
    }

    public static SearchLimits nodes(long nodes) {
        return NONE.withNodes(nodes);
    }

    public static SearchLimits millis(long millis) {
        return NONE.withMillis(millis);
    }

    public SearchLimits withDepth(int depth) {
        return new SearchLimits(depth, nodes, millis);
    }

    public SearchLimits withNodes(long nodes) {
        return new SearchLimits(depth, nodes, millis);
    }

    public SearchLimits withMillis(long millis) {
        return new SearchLimits(depth, nodes, millis);
    }

    /** The tighter of the two in everything. */
    public SearchLimits and(SearchLimits other) {
        return new SearchLimits(
                Math.min(depth, other.depth), Math.min(nodes, other.nodes), Math.min(millis, other.millis));
    }
}
