package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashSet;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Moves as text, both ways. */
class NotationTest {

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        Fen.START + ";e2e4;e4",
        Fen.START + ";g1f3;Nf3",
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;e1g1;O-O",
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;e1c1;O-O-O",
        "3k4/8/8/8/8/8/8/R3K3 w Q - 0 1;e1c1;O-O-O+",
        "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1;e5d6;exd6",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a7b8q;axb8=Q+",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a7a8n;a8=N",
        "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1;a1a8;Ra8#",
        // the file tells two knights apart
        "4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1;b1d2;Nbd2",
        // the rank, when they share a file
        "4k3/8/8/5N2/8/5N2/8/4K3 w - - 0 1;f3d4;N3d4",
        // the file is enough although one of the others shares the rank
        "4k3/8/8/R6R/8/8/8/4K3 w - - 0 1;a5d5;Rad5",
        // a third queen makes it the whole square
        "6k1/8/8/8/4Q2Q/8/8/K6Q w - - 0 1;h4e1;Qh4e1",
        // a pinned rival cannot go there, so nothing needs telling apart
        "4r1k1/8/8/8/8/8/4N3/N3K3 w - - 0 1;a1c2;Nc2",
        "4r1k1/8/8/8/8/8/2N1N3/4K3 w - - 0 1;c2d4;Nd4",
    })
    void movesAreWrittenAsOnAScoreSheet(String fen, String coordinates, String san) {
        Position position = Position.fromFen(fen);
        Move move = position.parseMove(coordinates);
        assertEquals(coordinates, move.toString());
        assertEquals(san, position.san(move));
        assertEquals(move, position.parseMove(san));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        Fen.START + ";Ng1f3;g1f3",
        Fen.START + ";Ngf3!?;g1f3",
        Fen.START + ";' e4 ';e2e4",
        Fen.START + ";e2-e4;e2e4",
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;0-0;e1g1",
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;0-0-0+;e1c1",
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;Kg1;e1g1",
        "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1;exd6 e.p.;e5d6",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a8Q;a7a8q",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;axb8=N;a7b8n",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a7a8R;a7a8r",
        "1b2k3/P7/8/8/8/8/8/1B2K3 w - - 0 1;Bd3;b1d3",
        "4k3/8/8/2p5/1P6/8/8/B3K3 w - - 0 1;bxc5;b4c5",
    })
    void textIsReadGenerously(String fen, String text, String coordinates) {
        assertEquals(coordinates, Position.fromFen(fen).parseMove(text).coordinates());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        Fen.START + ";e5;out of reach",
        Fen.START + ";Ke2;occupied",
        Fen.START + ";O-O;in the way",
        Fen.START + ";e7e5;not theirs to move",
        Fen.START + ";'';nothing",
        Fen.START + ";hello;no move",
        Fen.START + ";Nf3 Nf6;two moves",
        Fen.START + ";e4=Q;no promotion",
        "4k3/8/8/8/8/5N2/8/1N2K3 w - - 0 1;Nd2;either knight",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a8;promotes to what",
        "1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1;a7a8;promotes to what",
        "4r1k1/8/8/8/8/8/4N3/4K3 w - - 0 1;Nc3;pinned",
    })
    void textThatMeansNoOneMoveIsRefused(String fen, String text, String why) {
        Position position = Position.fromFen(fen);
        assertThrows(IllegalArgumentException.class, () -> position.parseMove(text), why);
    }

    /** Through random games, every legal move has a text of its own that is read back as that move. */
    @Test
    void everyMoveIsReadBackFromItsText() {
        SplittableRandom random = new SplittableRandom(5);
        for (int i = 0; i < 25; i++) {
            Game game = new Game();
            while (!game.isOver() && game.moves().size() < 160) {
                Position position = game.position();
                Set<String> texts = new HashSet<>();
                for (Move move : position.legalMoves()) {
                    String san = position.san(move);
                    texts.add(san);
                    assertEquals(move, position.parseMove(san));
                    assertEquals(move, position.parseMove(move.coordinates()));
                }
                assertEquals(position.legalMoves().size(), texts.size());
                game.play(position.legalMoves().get(random.nextInt(position.legalMoves().size())));
            }
        }
    }
}
