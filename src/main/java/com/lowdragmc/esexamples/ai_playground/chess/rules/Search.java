package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.Arrays;
import java.util.Comparator;
import java.util.function.BooleanSupplier;

/**
 * One look ahead from one position: iterative deepening alpha-beta over the transposition table, with a quiescence
 * search at its leaves. Used once and thrown away, except for the table.
 *
 * <p>Depth 1 always runs to its end, whatever the limits: it takes well under a millisecond and there is always a sane
 * move to give back.
 */
final class Search {

    static final int MATE = 32000;
    /** Scores this far from zero are mates; the rest of the way to {@link #MATE} is how many plies off. */
    static final int MATE_IN_SIGHT = MATE - 1000;
    /** A margin that no difference of two scores exceeds. */
    static final int ANY_MARGIN = 3 * MATE;

    private static final int INFINITE = MATE + 1;
    private static final int MAX_PLY = 100;
    private static final int LINE = MAX_PLY + 2;

    /** How often to look at the clock, in positions; a power of two. */
    private static final int CHECK_EVERY = 1024;

    // What moves are tried first. A quiet move's place is its history, within HISTORY_LIMIT of zero.
    private static final int TABLE_FIRST = 1 << 30;
    private static final int GOOD_CAPTURE = 1 << 28;
    private static final int KILLER = 1 << 27;
    private static final int BAD_CAPTURE = -(1 << 28);
    private static final int HISTORY_LIMIT = 16384;

    private static final int[] CAPTURE_VALUE = {100, 320, 335, 500, 980, 0};

    /** How many plies less deep to look at a quiet move, by depth and by how many were tried before it. */
    private static final int[][] LATE_REDUCTION = new int[SearchLimits.MAX_DEPTH + 1][64];

    static {
        for (int depth = 1; depth < LATE_REDUCTION.length; depth++) {
            for (int tried = 1; tried < 64; tried++) {
                LATE_REDUCTION[depth][tried] = (int) (0.7 + Math.log(depth) * Math.log(tried) / 2.3);
            }
        }
    }

    /** A move that can be made at the root, and what the search has made of it so far. */
    static final class Line {
        final int move;
        /** For the side at the root. No more than a bound for a move that fell short by more than the margin. */
        int score = -INFINITE;
        /** The moves expected, this one first. */
        int[] moves;

        private Line(int move) {
            this.move = move;
            moves = new int[] {move};
        }
    }

    private final Board board;
    private final Transpositions table;
    private final SearchLimits limits;
    private final BooleanSupplier cancelled;
    private final Evaluation evaluation = new Evaluation();
    private final long started = System.nanoTime();
    private final int root;

    private final int[][] moves = new int[MAX_PLY + 1][Board.MAX_MOVES];
    private final int[][] order = new int[MAX_PLY + 1][Board.MAX_MOVES];
    private final int[][] killers = new int[MAX_PLY + 1][2];
    private final int[] history = new int[12 * 64];
    private final int[][] lines = new int[LINE][LINE];
    private final int[] lineLengths = new int[LINE];
    private final int[] exchanges = new int[34];

    private Line[] rootLines;
    private int reached;
    private long nodes;
    private boolean interruptible;
    private boolean stopped;

    /** @param board its own to play on, with the keys of the game's positions before it */
    Search(Board board, Transpositions table, SearchLimits limits, BooleanSupplier cancelled) {
        this.board = board;
        this.table = table;
        this.limits = limits;
        this.cancelled = cancelled;
        root = board.past();
        int count = board.generate(moves[0], false);
        sortMoves(0, count, 0);
        rootLines = Arrays.stream(moves[0], 0, count).filter(board::legal).mapToObj(Line::new).toArray(Line[]::new);
        table.nextSearch();
    }

    /** The last depth looked at to its end. */
    int depth() {
        return reached;
    }

    long nodes() {
        return nodes;
    }

    long millis() {
        return (System.nanoTime() - started) / 1_000_000;
    }

    /** Looks for the best move as deep as the limits allow, and returns it. */
    Line best() {
        for (int next = 1; next <= limits.depth() && !(next > 1 && spent()); next++) {
            interruptible = next > 1;
            int score = next < 5 ? rootBest(next, -INFINITE, INFINITE) : aroundLast(next, rootLines[0].score);
            if (stopped) {
                break;
            }
            reached = next;
            // the next depth takes longer than all before it: once past half the time it would not finish
            if (foundMate(score) || rootLines.length == 1 && next >= 6 || millis() > limits.millis() / 2) {
                break;
            }
        }
        return rootLines[0];
    }

    /**
     * Scores every move as deep as the limits allow and returns them, best first.
     *
     * @param margin how far below the best a move may fall and still get its true score
     */
    Line[] all(int margin) {
        for (int next = 1; next <= limits.depth() && !(next > 1 && spent()); next++) {
            interruptible = next > 1;
            Line[] scored = scoreAll(next, margin);
            if (stopped) {
                break;
            }
            Arrays.sort(scored, Comparator.comparingInt((Line line) -> -line.score));
            rootLines = scored;
            reached = next;
            if (foundMate(scored[0].score) || millis() > limits.millis() / 2) {
                break;
            }
        }
        return rootLines;
    }

    /**
     * What a move looks like to someone who minds only the square the piece goes to, and not what the other side could
     * do elsewhere: the way people leave a piece hanging or walk into a fork.
     */
    int atFirstSight(Line line) {
        int takenBack = Board.takes(line.move) - board.exchange(line.move, exchanges);
        board.make(line.move);
        int score = -evaluation.of(board);
        board.unmake(line.move);
        return score - takenBack;
    }

    /** Whether a mate this near cannot turn out nearer by looking deeper. */
    private boolean foundMate(int score) {
        return Math.abs(score) >= MATE_IN_SIGHT && MATE - Math.abs(score) <= reached;
    }

    /** Searches close to the last depth's score, which cuts more, and wider when the score is not found there. */
    private int aroundLast(int depth, int last) {
        int width = 25;
        int alpha = Math.max(-INFINITE, last - width);
        int beta = Math.min(INFINITE, last + width);
        while (true) {
            int score = rootBest(depth, alpha, beta);
            if (stopped || score > alpha && score < beta) {
                return score;
            }
            width *= 4;
            if (score <= alpha) {
                alpha = width > 1000 ? -INFINITE : Math.max(-INFINITE, last - width);
            } else {
                beta = width > 1000 ? INFINITE : Math.min(INFINITE, last + width);
            }
        }
    }

    /** Leaves the best move found first among the root's, even when stopped: the last depth's best is tried first. */
    private int rootBest(int depth, int alpha, int beta) {
        int best = -INFINITE;
        for (int i = 0; i < rootLines.length; i++) {
            Line line = rootLines[i];
            board.make(line.move);
            int score;
            if (i == 0) {
                score = -negamax(depth - 1, 1, -beta, -alpha, true);
            } else {
                boolean late = depth >= 3 && i > 3 && !Board.noisy(line.move) && !board.inCheck();
                int reduction = late ? Math.min(depth - 2, LATE_REDUCTION[depth][Math.min(i, 63)] - 1) : 0;
                score = -negamax(depth - 1 - reduction, 1, -alpha - 1, -alpha, true);
                if (score > alpha && reduction > 0) {
                    score = -negamax(depth - 1, 1, -alpha - 1, -alpha, true);
                }
                if (score > alpha && score < beta) {
                    score = -negamax(depth - 1, 1, -beta, -alpha, true);
                }
            }
            board.unmake(line.move);
            if (stopped) {
                return best;
            }
            best = Math.max(best, score);
            if (score > alpha) {
                alpha = score;
                line.score = score;
                line.moves = lineAfter(line.move, 1);
                System.arraycopy(rootLines, 0, rootLines, 1, i);
                rootLines[0] = line;
                if (score >= beta) {
                    break;
                }
            }
        }
        return best;
    }

    private Line[] scoreAll(int depth, int margin) {
        Line[] scored = new Line[rootLines.length];
        int best = -INFINITE;
        for (int i = 0; i < scored.length; i++) {
            Line line = new Line(rootLines[i].move);
            board.make(line.move);
            int least = Math.max(-INFINITE, best - margin - 1);
            line.score = -negamax(depth - 1, 1, -INFINITE, -least, true);
            board.unmake(line.move);
            line.moves = lineAfter(line.move, 1);
            best = Math.max(best, line.score);
            scored[i] = line;
            if (stopped) {
                break;
            }
        }
        return scored;
    }

    /** @param mayPass whether to try passing: not twice in a row, which only leads back to the same position */
    private int negamax(int depth, int ply, int alpha, int beta, boolean mayPass) {
        lineLengths[ply] = 0;
        boolean inCheck = board.inCheck();
        if (board.insufficientMaterial()
                || board.repeated(root)
                || board.halfmoveClock >= 100 && (!inCheck || board.hasLegalMove())) {
            return 0;
        }
        if (inCheck) {
            depth++;
        }
        if (depth <= 0 || ply >= MAX_PLY) {
            return quiesce(ply, alpha, beta);
        }
        if (visit()) {
            return 0;
        }
        alpha = Math.max(alpha, -MATE + ply);
        beta = Math.min(beta, MATE - ply - 1);
        if (alpha >= beta) {
            return alpha;
        }

        boolean open = beta - alpha > 1;
        int tableMove = 0;
        long finding = table.get(board.key);
        if (finding != 0) {
            tableMove = Transpositions.move(finding);
            // near the fifty-move limit the same position is worth less than when it was stored
            if (!open && Transpositions.depth(finding) >= depth && board.halfmoveClock < 80) {
                int score = fromRoot(Transpositions.score(finding), ply);
                int bound = Transpositions.bound(finding);
                if (bound == Transpositions.EXACT
                        || bound == Transpositions.LOWER && score >= beta
                        || bound == Transpositions.UPPER && score <= alpha) {
                    return score;
                }
            }
        } else if (depth > 4) {
            depth--;
        }

        int standing = inCheck ? -INFINITE : evaluation.of(board);
        if (!open && !inCheck && Math.abs(beta) < MATE_IN_SIGHT && standing >= beta) {
            if (depth <= 6 && standing - 85 * depth >= beta) {
                return standing;
            }
            // A side that stays ahead even if it passes needs no closer look. With only pawns left, having to move can
            // be what loses, so there it proves nothing.
            if (mayPass && depth >= 3 && board.hasPieces()) {
                board.makeNull();
                int score = -negamax(depth - 4 - depth / 5, ply + 1, -beta, 1 - beta, false);
                board.unmakeNull();
                if (stopped) {
                    return 0;
                }
                if (score >= beta) {
                    return score >= MATE_IN_SIGHT ? beta : score;
                }
            }
        }
        int hopeless = !open && !inCheck && depth <= 4 && Math.abs(alpha) < MATE_IN_SIGHT
                ? standing + 80 + 90 * depth
                : INFINITE;

        int[] moves = this.moves[ply];
        int count = board.generate(moves, false);
        sortable(ply, count, tableMove);
        int asked = alpha;
        int best = -INFINITE;
        int bestMove = 0;
        int tried = 0;
        for (int i = 0; i < count; i++) {
            int move = pick(ply, i, count);
            board.make(move);
            if (board.leftInCheck()) {
                board.unmake(move);
                continue;
            }
            tried++;
            boolean quiet = !Board.noisy(move);
            boolean checks = board.inCheck();
            int score;
            if (tried == 1) {
                score = -negamax(depth - 1, ply + 1, -beta, -alpha, true);
            } else {
                if (hopeless <= alpha && quiet && !checks) {
                    board.unmake(move);
                    best = Math.max(best, hopeless);
                    continue;
                }
                int reduction = 0;
                if (depth >= 3 && tried > 3 && quiet && !checks && !inCheck) {
                    reduction = LATE_REDUCTION[Math.min(depth, SearchLimits.MAX_DEPTH)][Math.min(tried, 63)];
                    reduction -= history[Board.moved(move) << 6 | Board.to(move)] / 6000;
                    if (open || move == killers[ply][0] || move == killers[ply][1]) {
                        reduction--;
                    }
                    reduction = Math.max(0, Math.min(depth - 2, reduction));
                }
                score = -negamax(depth - 1 - reduction, ply + 1, -alpha - 1, -alpha, true);
                if (score > alpha && reduction > 0) {
                    score = -negamax(depth - 1, ply + 1, -alpha - 1, -alpha, true);
                }
                if (score > alpha && score < beta) {
                    score = -negamax(depth - 1, ply + 1, -beta, -alpha, true);
                }
            }
            board.unmake(move);
            if (stopped) {
                return 0;
            }
            if (score > best) {
                best = score;
                if (score > alpha) {
                    alpha = score;
                    bestMove = move;
                    keepLine(ply, move);
                    if (score >= beta) {
                        if (quiet) {
                            remember(ply, i, depth);
                        }
                        break;
                    }
                }
            }
        }
        if (tried == 0) {
            return inCheck ? -MATE + ply : 0;
        }
        int bound = best >= beta ? Transpositions.LOWER : best > asked ? Transpositions.EXACT : Transpositions.UPPER;
        table.put(board.key, bestMove, toTable(best, ply), Math.min(depth, 255), bound);
        return best;
    }

    /**
     * Follows captures, new queens and ways out of check until nothing hangs, so that no position is judged in the
     * middle of an exchange.
     */
    private int quiesce(int ply, int alpha, int beta) {
        lineLengths[ply] = 0;
        if (visit()) {
            return 0;
        }
        if (ply >= MAX_PLY) {
            return evaluation.of(board);
        }
        boolean inCheck = board.inCheck();
        int standing = -INFINITE;
        int best = -MATE + ply;
        if (!inCheck) {
            standing = evaluation.of(board);
            best = standing;
            if (best >= beta) {
                return best;
            }
            alpha = Math.max(alpha, best);
        }
        int[] moves = this.moves[ply];
        int count = board.generate(moves, !inCheck);
        sortable(ply, count, 0);
        for (int i = 0; i < count; i++) {
            int move = pick(ply, i, count);
            if (!inCheck) {
                if (order[ply][i] < 0) {
                    break;
                }
                int captured = Board.captured(move);
                int most = standing + 180
                        + (captured == Board.EMPTY ? 0 : CAPTURE_VALUE[captured % 6])
                        + (Board.promotion(move) == 0 ? 0 : CAPTURE_VALUE[Board.QUEEN]);
                if (most <= alpha) {
                    best = Math.max(best, most);
                    continue;
                }
            }
            board.make(move);
            if (board.leftInCheck()) {
                board.unmake(move);
                continue;
            }
            int score = -quiesce(ply + 1, -beta, -alpha);
            board.unmake(move);
            if (stopped) {
                return 0;
            }
            if (score > best) {
                best = score;
                if (score > alpha) {
                    alpha = score;
                    keepLine(ply, move);
                    if (score >= beta) {
                        break;
                    }
                }
            }
        }
        return best;
    }

    /** Counts a position and tells whether to stop. */
    private boolean visit() {
        nodes++;
        if (interruptible && !stopped && nodes % CHECK_EVERY == 0) {
            stopped = spent();
        }
        return stopped;
    }

    private boolean spent() {
        return nodes >= limits.nodes() || millis() >= limits.millis() || cancelled.getAsBoolean();
    }

    /** Gives each move of a ply its place: the table's, then captures that win, killers, quiet moves, bad captures. */
    private void sortable(int ply, int count, int tableMove) {
        int[] moves = this.moves[ply];
        int[] order = this.order[ply];
        int[] killers = this.killers[ply];
        for (int i = 0; i < count; i++) {
            int move = moves[i];
            int promotion = Board.promotion(move);
            int captured = Board.captured(move);
            if (tableMove != 0 && (move & 0x7FFF) == tableMove) {
                order[i] = TABLE_FIRST;
            } else if (promotion != 0 && promotion != Board.QUEEN) {
                order[i] = BAD_CAPTURE - 1000;
            } else if (captured != Board.EMPTY || promotion != 0) {
                int taken = captured == Board.EMPTY ? 0 : CAPTURE_VALUE[captured % 6];
                int taker = CAPTURE_VALUE[Board.moved(move) % 6];
                boolean wins = promotion == 0 && taken >= taker && taker > 0 || board.exchange(move, exchanges) >= 0;
                order[i] = (wins ? GOOD_CAPTURE : BAD_CAPTURE) + taken * 16 - taker / 10 + promotion * 100;
            } else if (move == killers[0] || move == killers[1]) {
                order[i] = move == killers[0] ? KILLER + 1 : KILLER;
            } else {
                order[i] = history[Board.moved(move) << 6 | Board.to(move)];
            }
        }
    }

    /** Swaps the best move left into place and returns it: most positions are done after one or two. */
    private int pick(int ply, int from, int count) {
        int[] moves = this.moves[ply];
        int[] order = this.order[ply];
        int best = from;
        for (int i = from + 1; i < count; i++) {
            if (order[i] > order[best]) {
                best = i;
            }
        }
        int move = moves[best];
        int place = order[best];
        moves[best] = moves[from];
        order[best] = order[from];
        moves[from] = move;
        order[from] = place;
        return move;
    }

    private void sortMoves(int ply, int count, int tableMove) {
        sortable(ply, count, tableMove);
        for (int i = 0; i < count; i++) {
            pick(ply, i, count);
        }
    }

    /** Notes that a quiet move refuted a position, and that the ones tried before it did not. */
    private void remember(int ply, int index, int depth) {
        int[] moves = this.moves[ply];
        int[] killers = this.killers[ply];
        if (killers[0] != moves[index]) {
            killers[1] = killers[0];
            killers[0] = moves[index];
        }
        int weight = Math.min(1600, depth * depth * 4 + 8 * depth);
        for (int i = 0; i <= index; i++) {
            if (!Board.noisy(moves[i])) {
                int slot = Board.moved(moves[i]) << 6 | Board.to(moves[i]);
                int change = i == index ? weight : -weight;
                history[slot] += change - history[slot] * weight / HISTORY_LIMIT;
            }
        }
    }

    private void keepLine(int ply, int move) {
        int length = lineLengths[ply + 1];
        lines[ply][0] = move;
        System.arraycopy(lines[ply + 1], 0, lines[ply], 1, length);
        lineLengths[ply] = length + 1;
    }

    private int[] lineAfter(int move, int ply) {
        int[] line = new int[lineLengths[ply] + 1];
        line[0] = move;
        System.arraycopy(lines[ply], 0, line, 1, lineLengths[ply]);
        return line;
    }

    /** The table keeps a mate as so far from its position; a search counts from the root. */
    private static int toTable(int score, int ply) {
        return score >= MATE_IN_SIGHT ? score + ply : score <= -MATE_IN_SIGHT ? score - ply : score;
    }

    private static int fromRoot(int score, int ply) {
        return score >= MATE_IN_SIGHT ? score - ply : score <= -MATE_IN_SIGHT ? score + ply : score;
    }
}
