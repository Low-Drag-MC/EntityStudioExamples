package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Counts every line of play to a depth and compares with the numbers other engines agree on
 * (chessprogramming.org/Perft_Results). A single wrong or missing move anywhere in the tree shows.
 */
class MoveGenerationTest {

    private static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq -";
    private static final String PINS = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - -";
    private static final String PROMOTIONS = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";
    private static final String PROMOTIONS_FLIPPED = "r2q1rk1/pP1p2pp/Q4n2/bbp1p3/Np6/1B3NBn/pPPP1PPP/R3K2R b KQ - 0 1";
    private static final String DISCOVERIES = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";
    private static final String MIDDLE_GAME = "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10";

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        Fen.START + ";1;20",
        Fen.START + ";2;400",
        Fen.START + ";3;8902",
        Fen.START + ";4;197281",
        Fen.START + ";5;4865609",
        KIWIPETE + ";1;48",
        KIWIPETE + ";2;2039",
        KIWIPETE + ";3;97862",
        KIWIPETE + ";4;4085603",
        PINS + ";1;14",
        PINS + ";2;191",
        PINS + ";3;2812",
        PINS + ";4;43238",
        PINS + ";5;674624",
        PROMOTIONS + ";1;6",
        PROMOTIONS + ";2;264",
        PROMOTIONS + ";3;9467",
        PROMOTIONS + ";4;422333",
        PROMOTIONS_FLIPPED + ";3;9467",
        PROMOTIONS_FLIPPED + ";4;422333",
        DISCOVERIES + ";1;44",
        DISCOVERIES + ";2;1486",
        DISCOVERIES + ";3;62379",
        DISCOVERIES + ";4;2103487",
        MIDDLE_GAME + ";3;89890",
        MIDDLE_GAME + ";4;3894594",
    })
    void theBoardFindsEveryMove(String fen, int depth, long lines) {
        assertEquals(lines, count(Fen.read(fen), depth, new int[depth][Board.MAX_MOVES]));
    }

    /** What a client stages a move by, counted over whole trees: the last ply's moves of each kind. */
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        Fen.START + ";4;197281;1576;0;0;0;469;8",
        KIWIPETE + ";3;97862;17102;45;3162;0;993;1",
        PINS + ";4;43238;3348;123;0;0;1680;17",
        PROMOTIONS + ";3;9467;1021;4;0;120;38;22",
    })
    void movesSayWhatTheyDo(
            String fen, int depth, int lines, int captures, int enPassant, int castles, int promotions, int checks,
            int mates) {
        Position position = Position.fromFen(fen);
        assertEquals(lines, count(position, depth, move -> true));
        assertEquals(captures, count(position, depth, Move::isCapture));
        assertEquals(enPassant, count(position, depth, Move::isEnPassant));
        assertEquals(castles, count(position, depth, Move::isCastling));
        assertEquals(promotions, count(position, depth, Move::isPromotion));
        assertEquals(checks, count(position, depth, Move::check));
        assertEquals(mates, count(position, depth, Move::mate));
    }

    /** The position with the most moves known, which has to fit the room kept for them. */
    @Test
    void thePositionWithTheMostMovesFits() {
        Position position = Position.fromFen("R6R/3Q4/1Q4Q1/4Q3/2Q4Q/Q4Q2/pp1Q4/kBNN1KB1 w - - 0 1");
        assertEquals(218, position.legalMoves().size());
    }

    private static long count(Board board, int depth, int[][] room) {
        if (depth == 0) {
            return 1;
        }
        int[] moves = room[depth - 1];
        int count = board.generate(moves, false);
        long lines = 0;
        for (int i = 0; i < count; i++) {
            int move = moves[i];
            board.make(move);
            if (!board.leftInCheck()) {
                lines += count(board, depth - 1, room);
            }
            board.unmake(move);
        }
        return lines;
    }

    private static long count(Position position, int depth, Predicate<Move> kind) {
        if (depth == 1) {
            return position.legalMoves().stream().filter(kind).count();
        }
        return position.legalMoves().stream()
                .mapToLong(move -> count(position.play(move), depth - 1, kind))
                .sum();
    }
}
