package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What the board keeps up to date move by move is what it would be if set up afresh. */
class BoardTest {

    @Test
    void playingAndTakingBackLeavesNothingBehind() {
        SplittableRandom random = new SplittableRandom(11);
        int[] moves = new int[Board.MAX_MOVES];
        for (int game = 0; game < 60; game++) {
            Board board = Fen.read(Fen.START);
            int[] played = new int[200];
            String[] fens = new String[200];
            int length = 0;
            while (length < 200) {
                int count = board.generate(moves, false);
                int move = count == 0 ? 0 : moves[random.nextInt(count)];
                if (move == 0 || !board.legal(move)) {
                    if (!board.hasLegalMove()) {
                        break;
                    }
                    continue;
                }
                fens[length] = Fen.write(board);
                played[length++] = move;
                board.make(move);
                assertSameAsAfresh(board);
            }
            while (length > 0) {
                board.unmake(played[--length]);
                assertEquals(fens[length], Fen.write(board));
                assertSameAsAfresh(board);
            }
        }
    }

    private static void assertSameAsAfresh(Board board) {
        Board afresh = Fen.read(Fen.write(board));
        assertEquals(afresh.key, board.key);
        assertEquals(afresh.middleScore, board.middleScore);
        assertEquals(afresh.endScore, board.endScore);
        assertEquals(afresh.phase, board.phase);
        assertArrayEquals(afresh.pieces, board.pieces);
        assertArrayEquals(afresh.sides, board.sides);
    }

    @Test
    void passingIsTakenBackWhole() {
        Board board = Position.START.play(Position.START.parseMove("e4")).board;
        String before = Fen.write(board);
        long key = board.key;
        board = new Board(board);
        board.makeNull();
        assertEquals(Board.WHITE, board.side);
        board.unmakeNull();
        assertEquals(before, Fen.write(board));
        assertEquals(key, board.key);
    }

    @ParameterizedTest
    @CsvSource({
        // a rook takes an undefended pawn
        "1k1r4/1pp4p/p7/4p3/8/P5P1/1PP4P/2K1R3 w - - 0 1, e1e5, 100",
        // a knight takes a pawn defended twice over, with everyone joining in behind
        "1k1r3q/1ppn3p/p4b2/4p3/8/P2N2P1/1PP1R1BP/2K1Q3 w - - 0 1, d3e5, -220",
        // a queen takes a pawn a pawn defends
        "4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1, d1d5, -850",
        // en passant, taken back
        "4k3/2p5/8/3pP3/8/8/8/4K3 w - d6 0 1, e5d6, 0",
        // the king takes back what nobody defends any more
        "4k3/8/2p5/3p4/4K3/8/3R4/8 w - - 0 1, d2d5, -300",
        // and not what a rook behind still does
        "3rk3/8/2p5/3p4/4K3/8/3R4/8 w - - 0 1, d2d5, -400",
        // a new queen that is taken at once was only a pawn
        "3rk3/2P5/8/8/8/8/8/4K3 w - - 0 1, c7c8q, -100",
        // a quiet move to a square a pawn guards
        "4k3/8/2p5/8/8/2N5/8/4K3 w - - 0 1, c3d5, -320",
    })
    void exchangesAreCountedToTheirEnd(String fen, String move, int won) {
        Position position = Position.fromFen(fen);
        assertEquals(won, position.board.exchange(code(position, move), new int[34]));
    }

    /** The number the board has for a move. */
    private static int code(Position position, String text) {
        Move move = position.parseMove(text);
        int[] codes = new int[Board.MAX_MOVES];
        int count = position.board.generate(codes, false);
        return Arrays.stream(codes, 0, count)
                .filter(code -> position.describe(code).equals(move))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void theEvaluationFavoursNeitherColour() {
        Evaluation evaluation = new Evaluation();
        for (String fen : new String[] {
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
            "8/8/4k3/8/8/2BN4/8/4K3 w - - 7 1",
            "4k3/P7/8/3pP3/8/8/8/4K2R w K - 0 1",
        }) {
            assertEquals(evaluation.of(Fen.read(fen)), evaluation.of(Fen.read(mirrored(fen))), fen);
        }
    }

    /** The same position with the colours changed over. */
    static String mirrored(String fen) {
        String[] fields = fen.split(" ");
        String[] ranks = fields[0].split("/");
        StringBuilder text = new StringBuilder();
        for (int i = 7; i >= 0; i--) {
            for (char letter : ranks[i].toCharArray()) {
                text.append(swapCase(letter));
            }
            text.append(i > 0 ? "/" : " ");
        }
        text.append(fields[1].equals("w") ? "b " : "w ");
        StringBuilder castling = new StringBuilder();
        for (char letter : "kqKQ".toCharArray()) {
            if (fields[2].indexOf(letter) >= 0) {
                castling.append(swapCase(letter));
            }
        }
        text.append(castling.isEmpty() ? "-" : castling).append(" - ");
        return text.append(fields[4]).append(' ').append(fields[5]).toString();
    }

    private static char swapCase(char letter) {
        return Character.isUpperCase(letter) ? Character.toLowerCase(letter) : Character.toUpperCase(letter);
    }

    @Test
    void theSearchSeesWhatTheGameRepeats() {
        Game game = new Game();
        for (String move : "Nf3 Nf6 Ng1 Ng8".split(" ")) {
            game.play(move);
        }
        Board board = new Board(game.position().board, game.pastKeys());
        assertFalse(board.repeated(board.past()), "stood twice, and that before the search");
        int root = board.past();
        for (String move : "Nf3 Nf6 Ng1 Ng8".split(" ")) {
            board.make(code(game.position(), move));
            game.play(move);
        }
        assertTrue(board.repeated(root));
        assertTrue(board.repeated(board.past()), "and three times counts wherever they were");
    }
}
