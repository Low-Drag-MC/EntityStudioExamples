package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** The computer player. Searches are bounded by positions looked at, so a slow machine plays the same moves. */
class OpponentTest {

    private static final BooleanSupplier NEVER = () -> false;

    private static Game game(String fen) {
        return new Game(Position.fromFen(fen));
    }

    private static Thought analyse(Game game, SearchLimits limits) {
        return new Opponent(Level.MASTER, 1).analyse(game, limits, NEVER);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1;1;Ra8#",
        "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4;1;Qxf7#",
        "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq g3 0 2;1;Qh4#",
        "r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 10;2;Nf6+",
        "1rb4r/pkPp3p/1b1P3n/1Q6/N3Pp2/8/P1P3PP/7K w - - 1 1;2;Qd5+",
        "kbK5/pp6/1P6/8/8/8/8/R7 w - - 0 1;2;Ra6",
        "r1b1kb1r/pppp1ppp/5q2/4n3/3KP3/2N3PN/PPP4P/R1BQ1B1R b kq - 0 1;3;Bc5+",
        "r3k2r/ppp2Npp/1b5n/4p2b/2B1P2q/BQP2P2/P5PP/RN5K w kq - 1 1;3;Bb5+",
        "2r3k1/p4p2/3Rp2p/1p2P1pK/8/1P4P1/P3Q2P/1q6 b - - 0 1;3;Qg6+",
        "r1b3kr/ppp1Bp1p/1b6/n2P4/2p3q1/2Q2N2/P4PPP/RN2R1K1 w - - 1 1;3;Qxh8+",
    })
    void forcedMatesAreFoundAndCounted(String fen, int mateIn, String first) {
        Game game = game(fen);
        Thought thought = analyse(game, SearchLimits.nodes(200_000));
        assertEquals(first, game.position().san(thought.move()));
        assertEquals(mateIn, thought.mateIn());
        assertTrue(thought.seesMate());
        assertEquals(2 * mateIn - 1, thought.line().size());
        thought.line().forEach(game::play);
        assertEquals(Result.Reason.CHECKMATE, game.result().reason(), "the line it expects ends in the mate");
    }

    @Test
    void theStrongestPlaysTheMateItSees() {
        Game game = game("r1b1kb1r/pppp1ppp/5q2/4n3/3KP3/2N3PN/PPP4P/R1BQ1B1R b kq - 0 1");
        Opponent opponent = new Opponent(Level.MASTER, 1);
        while (!game.isOver()) {
            game.play(opponent.choose(game, SearchLimits.nodes(200_000), NEVER).move());
        }
        assertEquals(Side.BLACK, game.result().winner());
        assertEquals(5, game.moves().size());
    }

    @Test
    void aMateAgainstItIsSeenToo() {
        // whatever the king does, the rooks mate on the last rank
        Thought thought = analyse(game("6k1/8/8/8/8/8/1R6/R5K1 b - - 0 1"), SearchLimits.nodes(300_000));
        assertTrue(thought.mateIn() < 0, "mate in " + thought.mateIn());
        assertTrue(thought.score() < 0);
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "8/8/3k4/8/8/8/8/Q3K3 w - - 0 1",
        "8/8/8/4k3/8/8/8/R3K3 w - - 0 1",
        "8/8/8/4k3/8/8/8/2B1KB2 w - - 0 1",
    })
    void wonEndingsAreWon(String fen) {
        Game game = game(fen);
        Opponent winner = new Opponent(Level.MASTER, 1);
        Opponent loser = new Opponent(Level.MASTER, 2);
        while (!game.isOver()) {
            Opponent mover = game.sideToMove() == Side.WHITE ? winner : loser;
            game.play(mover.choose(game, SearchLimits.nodes(20_000), NEVER).move());
        }
        assertEquals(Result.Reason.CHECKMATE, game.result().reason());
    }

    @Test
    void aLostGameIsSavedByRepetition() {
        // a rook behind and about to be mated, White has checks on e8 and h5 for ever
        Game game = game("6k1/6p1/8/7Q/8/8/rq4PP/7K w - - 0 1");
        Thought thought = analyse(game, SearchLimits.nodes(400_000));
        assertTrue(thought.move().check(), game.position().san(thought.move()));
        assertEquals(0, thought.score());
    }

    @Test
    void aWinIsNotRepeatedAway() {
        Game game = game("7k/8/8/8/8/8/R7/K7 w - - 0 1");
        for (String move : "Rb2 Kg8 Ra2 Kh8 Rb2 Kg8".split(" ")) {
            game.play(move);
        }
        // the rook going back to a2 would leave the third repetition to Black
        Thought thought = analyse(game, SearchLimits.nodes(50_000));
        assertNotEquals("Ra2", game.position().san(thought.move()));
        assertTrue(thought.score() > 300);
    }

    @Test
    void cancellingGivesTheBestSoFar() {
        Game game = game("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        for (Level level : Level.values()) {
            Thought atOnce = new Opponent(level, 4).choose(game, () -> true);
            assertTrue(game.position().legalMoves().contains(atOnce.move()));
            assertEquals(1, atOnce.depth(), "it always looks one move ahead");
        }
        AtomicInteger asked = new AtomicInteger();
        Thought later = new Opponent(Level.MASTER, 4).choose(game, () -> asked.incrementAndGet() > 50);
        assertEquals(51, asked.get(), "once told to stop it does not ask again");
        assertTrue(later.depth() > 1);
        assertTrue(game.position().legalMoves().contains(later.move()));
        assertEquals(later.move(), later.line().getFirst());
    }

    @Test
    void limitsAreKept() {
        Game game = game("r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10");
        assertEquals(3, analyse(game, SearchLimits.depth(3)).depth());
        assertTrue(analyse(game, SearchLimits.nodes(30_000)).nodes() <= 31_000);
        // a budget of no time at all still gives a move
        assertEquals(1, analyse(game, SearchLimits.millis(0)).depth());
        Thought timed = analyse(game, SearchLimits.millis(150));
        assertTrue(timed.millis() < 1_000, timed.millis() + " ms");
    }

    @Test
    void aFinishedGameHasNoMoveToChoose() {
        Game game = game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        assertThrows(IllegalStateException.class, () -> new Opponent(Level.CLUB, 1).choose(game, NEVER));
    }

    @Test
    void theBookHoldsTheCommonOpenings() {
        // reading it also proves every line legal
        assertTrue(OpeningBook.STANDARD.lines() >= 40);
        Set<String> firstMoves = new HashSet<>();
        Set<String> openings = new HashSet<>();
        for (int seed = 0; seed < 40; seed++) {
            Opponent opponent = new Opponent(Level.MASTER, seed);
            Game game = new Game();
            for (int i = 0; i < 6; i++) {
                Thought thought = opponent.choose(game, SearchLimits.nodes(1), NEVER);
                assertTrue(thought.fromBook());
                game.play(thought.move());
            }
            firstMoves.add(game.sanMoves().getFirst());
            openings.add(game.save());
        }
        assertTrue(firstMoves.containsAll(Set.of("e4", "d4")), firstMoves.toString());
        assertTrue(openings.size() > 10, openings.size() + " different openings");
    }

    @ParameterizedTest
    @EnumSource(Level.class)
    void theSameSeedPlaysTheSameGame(Level level) {
        assertEquals(selfPlay(level, level, 9, 3_000, 40).save(), selfPlay(level, level, 9, 3_000, 40).save());
        assertNotEquals(selfPlay(level, level, 9, 3_000, 40).save(), selfPlay(level, level, 10, 3_000, 40).save());
    }

    /** What a move of a weak player's still has to be: they lose by overlooking things, not by refusing presents. */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "rnb1kbnr/ppp1pppp/8/3q4/8/2N5/PPPP1PPP/R1BQKBNR w KQkq - 0 3;Nxd5",
        "r1b1k1nr/pppp1ppp/2n5/2b1p1q1/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 1 5;Nxg5 Bxg5",
        "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P1Q1/3P4/PPP2PPP/RNB1K1NR b KQkq - 2 5;Nxg4",
        "4k3/pp3ppp/8/3q4/8/8/PP3PPP/3RK3 w - - 0 1;Rxd5",
    })
    void beginnersTakeAQueenLeftHanging(String fen, String takes) {
        Game game = game(fen);
        long taken = IntStream.range(0, 200)
                .mapToObj(seed -> new Opponent(Level.BEGINNER, seed).choose(game, NEVER).move())
                .filter(move -> List.of(takes.split(" ")).contains(game.position().san(move)))
                .count();
        assertTrue(taken > 160, taken + " of 200");
    }

    @Test
    void beginnersMakeMistakesTheStrongDoNot() {
        // the knight on f3 is attacked by a pawn: leaving it there is the kind of thing a beginner does
        Game game = game("rnbqkbnr/1ppp1p1p/p7/8/4PppP/P4N2/1PPP2P1/RNBQKB1R w KQkq - 0 6");
        assertEquals(0, leavesTheKnight(game, Level.EXPERT));
        int left = leavesTheKnight(game, Level.BEGINNER);
        assertTrue(left > 2 && left < 50, left + " of 100");
    }

    private static int leavesTheKnight(Game game, Level level) {
        return (int) IntStream.range(0, 100)
                .parallel()
                .mapToObj(seed -> new Opponent(level, seed).choose(game, SearchLimits.nodes(20_000), NEVER).move())
                .filter(move -> move.piece() != Piece.WHITE_KNIGHT)
                .count();
    }

    /** Twenty games between all levels. The game itself refuses a move that is not legal. */
    @Test
    void onlyLegalMovesArePlayed() {
        IntStream.range(0, 20).parallel().forEach(seed -> {
            Level white = Level.ofNumber(seed % 5 + 1);
            Level black = Level.ofNumber((seed / 5 + seed) % 5 + 1);
            Game game = selfPlay(white, black, seed, 8_000, 300);
            assertTrue(game.isOver() || game.moves().size() == 300);
            Game replayed = Game.load(game.save());
            assertEquals(game.position(), replayed.position());
        });
    }

    @ParameterizedTest
    @CsvSource({
        "CASUAL, BEGINNER, 40, 100000",
        "CLUB, CASUAL, 20, 100000",
        "EXPERT, CLUB, 10, 100000",
        "MASTER, EXPERT, 8, 60000",
    })
    void eachLevelBeatsTheOneBelow(Level stronger, Level weaker, int games, long nodes) {
        double points = IntStream.range(0, games)
                .parallel()
                .mapToDouble(i -> {
                    boolean white = i % 2 == 0;
                    Game game = selfPlay(white ? stronger : weaker, white ? weaker : stronger, i / 2, nodes, 400);
                    Side winner = game.result().winner();
                    return winner == null ? 0.5 : (winner == Side.WHITE) == white ? 1 : 0;
                })
                .sum();
        assertTrue(points >= 0.75 * games, points + " of " + games);
    }

    private static Game selfPlay(Level white, Level black, long seed, long nodes, int longest) {
        Opponent first = new Opponent(white, seed);
        Opponent second = new Opponent(black, seed + 1000);
        Game game = new Game();
        while (!game.isOver() && game.moves().size() < longest) {
            if (game.claimableDraw().isPresent()) {
                game.claimDraw();
                break;
            }
            Opponent mover = game.sideToMove() == Side.WHITE ? first : second;
            game.play(mover.choose(game, SearchLimits.nodes(nodes), NEVER).move());
        }
        return game;
    }

    @Test
    void levelsAreNumberedFromWeakToStrong() {
        assertEquals(Level.BEGINNER, Level.ofNumber(1));
        assertEquals(5, Level.MASTER.number());
        assertThrows(IllegalArgumentException.class, () -> Level.ofNumber(6));
    }
}
