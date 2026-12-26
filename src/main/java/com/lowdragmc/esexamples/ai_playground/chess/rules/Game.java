package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * A game being played: its positions from the first to the one on the board, the moves between them and how it stands.
 *
 * <p>Not for several threads at once. To let an {@link Opponent} think elsewhere while the game stays in use, give it a
 * {@link #copy}, which costs next to nothing.
 */
public final class Game {

    /** What a save writes for the position every game starts from. */
    private static final String STANDARD_START = "startpos";

    private static final String RESIGNED = "resigned ";
    private static final String CLAIMED = "claimed";
    private static final String AGREED = "agreed";

    private final List<Position> positions = new ArrayList<>();
    private final List<Move> moves = new ArrayList<>();
    private Result result;
    /** What ended the game other than a move, as a save writes it, or empty. */
    private String ending = "";

    public Game() {
        this(Position.START);
    }

    public Game(Position start) {
        positions.add(start);
        result = judge();
    }

    private Game(Game other) {
        positions.addAll(other.positions);
        moves.addAll(other.moves);
        result = other.result;
        ending = other.ending;
    }

    public Game copy() {
        return new Game(this);
    }

    public Position start() {
        return positions.getFirst();
    }

    /** The position on the board now. */
    public Position position() {
        return positions.getLast();
    }

    /** The position after so many moves by either side; 0 is the start. */
    public Position positionAfter(int moves) {
        return positions.get(moves);
    }

    public Side sideToMove() {
        return position().sideToMove();
    }

    /** The moves played, both sides' in turn. */
    public List<Move> moves() {
        return List.copyOf(moves);
    }

    public @Nullable Move lastMove() {
        return moves.isEmpty() ? null : moves.getLast();
    }

    /** The moves played as score sheets write them: "e4", "e5", "Nf3". */
    public List<String> sanMoves() {
        List<String> text = new ArrayList<>(moves.size());
        for (int i = 0; i < moves.size(); i++) {
            text.add(positions.get(i).san(moves.get(i)));
        }
        return text;
    }

    /** The moves and the result in one line: "1. e4 e5 2. Nf3 *". */
    public String scoreSheet() {
        StringBuilder text = new StringBuilder();
        List<String> san = sanMoves();
        for (int i = 0; i < san.size(); i++) {
            Position before = positions.get(i);
            if (before.sideToMove() == Side.WHITE) {
                text.append(before.fullmoveNumber()).append(". ");
            } else if (i == 0) {
                text.append(before.fullmoveNumber()).append("... ");
            }
            text.append(san.get(i)).append(' ');
        }
        return text.append(result.score()).toString();
    }

    public Result result() {
        return result;
    }

    public boolean isOver() {
        return result.isOver();
    }

    /**
     * Plays a move of the current position.
     *
     * @throws IllegalArgumentException if it is not legal
     * @throws IllegalStateException if the game is over
     */
    public void play(Move move) {
        requireOngoing();
        positions.add(position().play(move));
        moves.add(move);
        result = judge();
    }

    /** Plays the move a text means and returns it, see {@link Position#parseMove}. */
    public Move play(String move) {
        requireOngoing();
        Move meant = position().parseMove(move);
        play(meant);
        return meant;
    }

    /** Takes back the last move and whatever ended the game after it. Empty when there is no move to take back. */
    public Optional<Move> undo() {
        ending = "";
        Optional<Move> undone = Optional.empty();
        if (!moves.isEmpty()) {
            positions.removeLast();
            undone = Optional.of(moves.removeLast());
        }
        result = judge();
        return undone;
    }

    public void resign(Side loser) {
        requireOngoing();
        ending = RESIGNED + loser.letter();
        result = Result.win(loser.other(), Result.Reason.RESIGNATION);
    }

    /** Ends the game in a draw both players want. */
    public void agreeDraw() {
        requireOngoing();
        ending = AGREED;
        result = Result.draw(Result.Reason.AGREEMENT);
    }

    /**
     * What a player may claim a draw for now, if anything. The rules leave it to the players: unclaimed, the game goes
     * on until the position has stood five times or seventy-five moves have passed.
     */
    public Optional<Result.Reason> claimableDraw() {
        if (isOver()) {
            return Optional.empty();
        }
        if (repetitions() >= 3) {
            return Optional.of(Result.Reason.THREEFOLD_REPETITION);
        }
        return position().halfmoveClock() >= 100 ? Optional.of(Result.Reason.FIFTY_MOVES) : Optional.empty();
    }

    /** Ends the game for the {@link #claimableDraw}. */
    public void claimDraw() {
        requireOngoing();
        Result.Reason reason =
                claimableDraw().orElseThrow(() -> new IllegalStateException("there is no draw to claim"));
        ending = CLAIMED;
        result = Result.draw(reason);
    }

    /** How many times the position on the board has stood, this time included. */
    public int repetitions() {
        Position now = position();
        int last = positions.size() - 1;
        int count = 1;
        for (int i = last - 2; i >= 0 && i >= last - now.halfmoveClock(); i -= 2) {
            if (positions.get(i).repeats(now)) {
                count++;
            }
        }
        return count;
    }

    /** The game as one line for a block or an entity to save: where it started, its moves, and how it was ended. */
    public String save() {
        StringBuilder text = new StringBuilder();
        text.append(start().equals(Position.START) ? STANDARD_START : start().fen()).append('|');
        for (int i = 0; i < moves.size(); i++) {
            text.append(i == 0 ? "" : " ").append(moves.get(i).coordinates());
        }
        return text.append('|').append(ending).toString();
    }

    /**
     * The game a {@link #save} wrote.
     *
     * @throws IllegalArgumentException if it is not one, or its moves break the rules
     */
    public static Game load(String save) {
        String[] parts = save.split("\\|", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("not a saved game: \"" + save + "\"");
        }
        Game game = new Game(parts[0].equals(STANDARD_START) ? Position.START : Position.fromFen(parts[0]));
        try {
            for (String move : parts[1].isEmpty() ? new String[0] : parts[1].split(" ")) {
                game.play(move);
            }
            switch (parts[2]) {
                case "" -> {}
                case RESIGNED + "w" -> game.resign(Side.WHITE);
                case RESIGNED + "b" -> game.resign(Side.BLACK);
                case CLAIMED -> game.claimDraw();
                case AGREED -> game.agreeDraw();
                default -> throw new IllegalArgumentException("no game ends \"" + parts[2] + "\"");
            }
        } catch (IllegalStateException e) {
            throw new IllegalArgumentException("a saved game goes on after its end: \"" + save + "\"", e);
        }
        return game;
    }

    private Result judge() {
        Position now = position();
        if (now.legalMoves().isEmpty()) {
            return now.inCheck()
                    ? Result.win(now.sideToMove().other(), Result.Reason.CHECKMATE)
                    : Result.draw(Result.Reason.STALEMATE);
        }
        if (now.hasInsufficientMaterial()) {
            return Result.draw(Result.Reason.INSUFFICIENT_MATERIAL);
        }
        if (now.halfmoveClock() >= 150) {
            return Result.draw(Result.Reason.SEVENTY_FIVE_MOVES);
        }
        if (repetitions() >= 5) {
            return Result.draw(Result.Reason.FIVEFOLD_REPETITION);
        }
        return Result.ONGOING;
    }

    private void requireOngoing() {
        if (isOver()) {
            throw new IllegalStateException("the game is over: " + result);
        }
    }

    /** The keys of the positions before this one, oldest first, for the search to know what would repeat. */
    long[] pastKeys() {
        long[] keys = new long[moves.size()];
        for (int i = 0; i < keys.length; i++) {
            keys[i] = positions.get(i).board.key;
        }
        return keys;
    }
}
