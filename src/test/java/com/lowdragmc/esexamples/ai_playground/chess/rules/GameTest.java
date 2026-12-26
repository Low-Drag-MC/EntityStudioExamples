package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowdragmc.esexamples.ai_playground.chess.rules.Result.Outcome;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Result.Reason;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Whole games: how they end, what is taken back, and what a save keeps. */
class GameTest {

    private static final String SHUFFLE = "Nf3 Nf6 Ng1 Ng8 ";

    private static Game game(String moves) {
        return play(new Game(), moves);
    }

    private static Game from(String fen, String moves) {
        return play(new Game(Position.fromFen(fen)), moves);
    }

    private static Game play(Game game, String moves) {
        for (String move : moves.isBlank() ? new String[0] : moves.strip().split(" +")) {
            game.play(move);
        }
        return game;
    }

    private static void assertEnded(Outcome outcome, Reason reason, Game game) {
        assertEquals(new Result(outcome, reason), game.result());
        assertTrue(game.isOver());
        assertThrows(IllegalStateException.class, () -> game.play("e4"));
        assertThrows(IllegalStateException.class, () -> game.resign(Side.WHITE));
        assertThrows(IllegalStateException.class, game::agreeDraw);
        assertThrows(IllegalStateException.class, game::claimDraw);
        assertEquals(Optional.empty(), game.claimableDraw());
    }

    @Test
    void checkmateWins() {
        Game game = game("f3 e5 g4 Qh4#");
        assertEnded(Outcome.BLACK_WINS, Reason.CHECKMATE, game);
        assertEquals(Side.BLACK, game.result().winner());
        assertEquals("1. f3 e5 2. g4 Qh4# 0-1", game.scoreSheet());
        assertEnded(Outcome.WHITE_WINS, Reason.CHECKMATE, game("e4 e5 Bc4 Nc6 Qh5 Nf6 Qxf7#"));
    }

    @Test
    void stalemateIsADraw() {
        assertEnded(Outcome.DRAW, Reason.STALEMATE, from("7k/8/6K1/8/8/8/8/5Q2 w - - 0 1", "Qf7"));
        // the shortest from the start, with nearly everyone still there
        assertEnded(Outcome.DRAW, Reason.STALEMATE, game(
                "e3 a5 Qh5 Ra6 Qxa5 h5 h4 Rah6 Qxc7 f6 Qxd7+ Kf7 Qxb7 Qd3 Qxb8 Qh7 Qxc8 Kg6 Qe6"));
    }

    @Test
    void theGameIsDrawnOnceNobodyCanMate() {
        Game game = from("4k3/8/8/8/8/8/3p4/4K3 w - - 0 1", "Kxd2");
        assertEnded(Outcome.DRAW, Reason.INSUFFICIENT_MATERIAL, game);
        assertEquals("1/2-1/2", game.result().score());
        assertNull(game.result().winner());
    }

    @Test
    void aPositionThatStoodThreeTimesMayBeClaimed() {
        Game game = game(SHUFFLE);
        assertEquals(2, game.repetitions());
        assertEquals(Optional.empty(), game.claimableDraw());
        assertThrows(IllegalStateException.class, game::claimDraw);
        play(game, SHUFFLE);
        assertEquals(3, game.repetitions());
        assertEquals(Optional.of(Reason.THREEFOLD_REPETITION), game.claimableDraw());
        assertFalse(game.isOver(), "it is for the players to claim");
        game.claimDraw();
        assertEnded(Outcome.DRAW, Reason.THREEFOLD_REPETITION, game);
    }

    @Test
    void aPositionThatStoodFiveTimesEndsTheGame() {
        Game game = game(SHUFFLE.repeat(3) + "Nf3 Nf6 Ng1");
        assertFalse(game.isOver());
        game.play("Ng8");
        assertEnded(Outcome.DRAW, Reason.FIVEFOLD_REPETITION, game);
    }

    @Test
    void positionsWithOtherRightsAreNotRepeated() {
        // the first time round Black may still castle
        Game game = from("r3k3/8/8/8/8/8/8/4K2R b q - 0 1", "Kd8 Kd1 Ke8 Ke1");
        assertEquals(1, game.repetitions());
        play(game, "Kd8 Kd1 Ke8 Ke1");
        assertEquals(2, game.repetitions());
        // here a pawn could be taken en passant, and one move later no longer
        Game passing = from("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1", "d5 Kd1 Kd8 Ke1 Ke8");
        assertEquals(1, passing.repetitions());
        // there no pawn could, so the double step changes nothing
        Game idle = from("4k3/3p4/8/8/8/8/8/4K3 b - - 0 1", "d5 Kd1 Kd8 Ke1 Ke8");
        assertEquals(2, idle.repetitions());
    }

    @Test
    void repetitionsNeedNotFollowEachOther() {
        Game game = game("Nf3 Nf6 Ng1 Ng8 Nc3 Nc6 Nb1 Nb8");
        assertEquals(3, game.repetitions());
    }

    @Test
    void fiftyMovesMayBeClaimedAndSeventyFiveEndTheGame() {
        Game game = from("4k3/8/8/8/8/8/8/4K2R w - - 99 80", "");
        assertEquals(Optional.empty(), game.claimableDraw());
        game.play("Rh2");
        assertEquals(Optional.of(Reason.FIFTY_MOVES), game.claimableDraw());
        Game claimed = game.copy();
        claimed.claimDraw();
        assertEnded(Outcome.DRAW, Reason.FIFTY_MOVES, claimed);
        assertFalse(game.isOver());

        Game longer = from("4k3/8/8/8/8/8/8/4K2R w - - 149 105", "");
        assertFalse(longer.isOver());
        longer.play("Rh2");
        assertEnded(Outcome.DRAW, Reason.SEVENTY_FIVE_MOVES, longer);
    }

    @Test
    void pawnMovesAndCapturesStartTheCountAgain() {
        assertEquals(0, from("4k3/8/8/8/8/8/4P3/4K3 w - - 99 80", "e4").position().halfmoveClock());
        assertEquals(0, from("4k3/8/8/8/8/8/3n4/R3K3 w - - 99 80", "Kxd2").position().halfmoveClock());
        assertEquals(100, from("4k3/8/8/8/8/8/8/R3K3 w Q - 99 80", "O-O-O").position().halfmoveClock());
    }

    @Test
    void mateOnTheLastMoveCountsBeforeTheDraw() {
        assertEnded(
                Outcome.WHITE_WINS,
                Reason.CHECKMATE,
                from("6k1/5ppp/8/8/8/8/8/R3K3 w - - 149 120", "Ra8"));
    }

    @Test
    void resigningAndAgreeingEndTheGame() {
        Game game = game("e4 e5");
        game.resign(Side.WHITE);
        assertEnded(Outcome.BLACK_WINS, Reason.RESIGNATION, game);
        Game agreed = game("e4 e5");
        agreed.agreeDraw();
        assertEnded(Outcome.DRAW, Reason.AGREEMENT, agreed);
    }

    @Test
    void undoTakesBackMovesAndEndings() {
        Game game = game("f3 e5 g4 Qh4#");
        Move mate = game.lastMove();
        assertEquals(Optional.of(mate), game.undo());
        assertEquals(Result.ONGOING, game.result());
        assertEquals(List.of("f3", "e5", "g4"), game.sanMoves());
        assertEquals(Side.BLACK, game.sideToMove());
        game.resign(Side.BLACK);
        assertEquals(Square.of("g4"), game.undo().orElseThrow().to());
        assertFalse(game.isOver());
        game.undo();
        game.undo();
        assertEquals(Position.START, game.position());
        assertEquals(Optional.empty(), game.undo());
        assertNull(game.lastMove());
        // a repetition undone is not counted again
        Game shuffled = game(SHUFFLE.repeat(2));
        shuffled.undo();
        shuffled.play("Ng8");
        assertEquals(3, shuffled.repetitions());
    }

    @Test
    void aCopyGoesItsOwnWay() {
        Game game = game("e4 e5");
        Game copy = game.copy();
        copy.play("Nf3");
        assertEquals(2, game.moves().size());
        assertEquals(3, copy.moves().size());
        assertEquals(game.position(), copy.positionAfter(2));
    }

    @Test
    void theScoreSheetCountsFromWhereTheGameStarted() {
        Game game = from("4k3/8/8/8/8/8/4P3/4K3 b - - 0 12", "Kd7 e4 Ke6");
        assertEquals("12... Kd7 13. e4 Ke6 *", game.scoreSheet());
    }

    @Test
    void savedGamesComeBackWhole() {
        assertEquals("startpos||", new Game().save());
        assertEquals("startpos|e2e4 e7e5|", game("e4 e5").save());
        Game resigned = game("e4 e5");
        resigned.resign(Side.BLACK);
        Game agreed = from("4k3/P7/8/8/8/8/8/4K3 w - - 3 40", "a8=R Kd7");
        agreed.agreeDraw();
        Game claimed = game(SHUFFLE.repeat(2));
        claimed.claimDraw();
        for (Game game : List.of(
                new Game(), game("e4 e5 Nf3"), resigned, agreed, claimed, game("f3 e5 g4 Qh4#"),
                game(SHUFFLE.repeat(2)))) {
            assertSame(game, Game.load(game.save()));
        }
    }

    @Test
    void anyGameSurvivesBeingSaved() {
        SplittableRandom random = new SplittableRandom(3);
        for (int i = 0; i < 40; i++) {
            Game game = new Game();
            int length = random.nextInt(300);
            while (!game.isOver() && game.moves().size() < length) {
                List<Move> moves = game.position().legalMoves();
                game.play(moves.get(random.nextInt(moves.size())));
            }
            assertSame(game, Game.load(game.save()));
        }
    }

    private static void assertSame(Game game, Game loaded) {
        assertEquals(game.start(), loaded.start());
        assertEquals(game.moves(), loaded.moves());
        assertEquals(game.position(), loaded.position());
        assertEquals(game.result(), loaded.result());
        assertEquals(game.repetitions(), loaded.repetitions());
        assertEquals(game.claimableDraw(), loaded.claimableDraw());
        assertEquals(game.save(), loaded.save());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "startpos",
        "startpos|e2e4",
        "startpos|e2e5|",
        "nonsense||",
        "startpos||claimed",
        "startpos||left",
        "startpos|f2f3 e7e5 g2g4 d8h4 a2a3|",
        "startpos|f2f3 e7e5 g2g4 d8h4|resigned w",
        "startpos|e2e4  e7e5|",
    })
    void brokenSavesAreRefused(String save) {
        assertThrows(IllegalArgumentException.class, () -> Game.load(save));
    }
}
