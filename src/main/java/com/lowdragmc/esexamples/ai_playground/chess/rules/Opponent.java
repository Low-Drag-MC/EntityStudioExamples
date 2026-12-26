package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.BooleanSupplier;

/**
 * A computer player. It thinks on the thread that asks it and starts none of its own; one opponent thinks about one
 * move at a time, and a second question waits for the first.
 *
 * <p>Its seed decides which openings and which of several good moves it plays. All levels but the strongest, which goes
 * by the clock, play the same game again for the same seed and the same moves against them.
 */
public final class Opponent {

    private final Level level;
    private final long seed;
    private Transpositions table;

    public Opponent(Level level, long seed) {
        this.level = level;
        this.seed = seed;
    }

    public Level level() {
        return level;
    }

    /** Chooses a move as its level does, in the time its level takes. See the other {@code choose}. */
    public Thought choose(Game game, BooleanSupplier cancelled) {
        return choose(game, SearchLimits.NONE, cancelled);
    }

    /**
     * Chooses a move for the side to move as its level does.
     *
     * @param game not to be changed meanwhile: from another thread, pass a {@link Game#copy}
     * @param limits what to stay within besides the level's own {@link Level#limits}
     * @param cancelled asked every millisecond or so; once true, the best move found so far is returned at once
     * @throws IllegalStateException if the game is over
     */
    public synchronized Thought choose(Game game, SearchLimits limits, BooleanSupplier cancelled) {
        requireOngoing(game);
        Position position = game.position();
        int played = game.moves().size();
        SplittableRandom random = new SplittableRandom(seed ^ position.board.key + played * 0x9E3779B97F4A7C15L);
        if (played < level.bookMoves) {
            Optional<Move> known = OpeningBook.STANDARD.pick(position, random);
            if (known.isPresent()) {
                return new Thought(known.get(), 0, 0, List.of(known.get()), 0, 0, true);
            }
        }
        if (level.margin == 0) {
            return analyse(game, limits.and(level.limits()), cancelled);
        }
        // what an earlier move left in the table would make this one depend on it
        table().clear();
        Search search = search(game, limits.and(level.limits()), cancelled);
        Search.Line[] lines = search.all(level.oversight > 0 ? Search.ANY_MARGIN : level.margin);
        return thought(position, search, settleFor(search, lines, random));
    }

    /**
     * Finds the best move it can within the limits, whatever its level: no opening book and no mistakes. For hints, and
     * for judging a game.
     *
     * @throws IllegalStateException if the game is over
     */
    public synchronized Thought analyse(Game game, SearchLimits limits, BooleanSupplier cancelled) {
        requireOngoing(game);
        Search search = search(game, limits, cancelled);
        return thought(game.position(), search, search.best());
    }

    /** Picks among the moves that look about as good as the best, now and then at first sight only. */
    private Search.Line settleFor(Search search, Search.Line[] lines, SplittableRandom random) {
        boolean careless = random.nextDouble() < level.oversight;
        int[] judged = new int[lines.length];
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < lines.length; i++) {
            judged[i] = careless ? search.atFirstSight(lines[i]) : lines[i].score;
            best = Math.max(best, judged[i]);
        }
        // a mate it sees it plays, and the shortest: choosing among mates it might put one off for ever
        int margin = best >= Search.MATE_IN_SIGHT ? 0 : level.margin;
        double[] weights = new double[lines.length];
        double total = 0;
        for (int i = 0; i < lines.length; i++) {
            int worse = best - judged[i];
            weights[i] = worse > margin ? 0 : Math.exp(-worse / (double) level.looseness);
            total += weights[i];
        }
        double drawn = random.nextDouble() * total;
        int chosen = 0;
        for (int i = 0; i < lines.length; i++) {
            if (weights[i] > 0) {
                chosen = i;
                drawn -= weights[i];
                if (drawn < 0) {
                    break;
                }
            }
        }
        return lines[chosen];
    }

    private Search search(Game game, SearchLimits limits, BooleanSupplier cancelled) {
        return new Search(new Board(game.position().board, game.pastKeys()), table(), limits, cancelled);
    }

    private Transpositions table() {
        if (table == null) {
            table = new Transpositions(level.tableLog2);
        }
        return table;
    }

    private static Thought thought(Position position, Search search, Search.Line line) {
        List<Move> moves = new ArrayList<>();
        Position at = position;
        for (int code : line.moves) {
            moves.add(at.describe(code));
            at = at.after(code);
        }
        return new Thought(
                moves.getFirst(), line.score, search.depth(), moves, search.nodes(), search.millis(), false);
    }

    private static void requireOngoing(Game game) {
        if (game.isOver()) {
            throw new IllegalStateException("the game is over: " + game.result());
        }
    }
}
