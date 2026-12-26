package com.lowdragmc.esexamples.ai_playground.chess.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Positions read from and written to FEN, and the moves the odder rules allow in them. */
class PositionTest {

    private static Position fen(String fen) {
        return Position.fromFen(fen);
    }

    private static Set<String> destinations(Position position, String from) {
        return position.destinations(Square.of(from)).stream()
                .map(Square::toString)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static boolean allows(Position position, String coordinates) {
        return position.legalMoves().stream().anyMatch(move -> move.coordinates().equals(coordinates));
    }

    @Test
    void squaresAreNamedAndNumbered() {
        assertEquals(new Square(4, 3), Square.of("e4"));
        assertEquals("h8", Square.at(63).toString());
        assertEquals(0, Square.of("a1").index());
        assertFalse(Square.of("a1").light());
        assertTrue(Square.of("h1").light());
        assertThrows(IllegalArgumentException.class, () -> Square.of("i1"));
        assertThrows(IllegalArgumentException.class, () -> Square.of("a9"));
        assertThrows(IllegalArgumentException.class, () -> new Square(8, 0));
    }

    @Test
    void theStartHasEveryoneInPlace() {
        Position start = Position.START;
        assertEquals(32, start.pieces().size());
        assertEquals(Piece.WHITE_QUEEN, start.pieceAt(Square.of("d1")));
        assertEquals(Piece.BLACK_KING, start.pieceAt(Square.of("e8")));
        assertNull(start.pieceAt(Square.of("e4")));
        assertEquals(Side.WHITE, start.sideToMove());
        assertEquals(Square.of("e8"), start.kingSquare(Side.BLACK));
        assertEquals(20, start.legalMoves().size());
        assertEquals(Set.of("a3", "c3"), destinations(start, "b1"));
        assertEquals(Set.of(), destinations(start, "e4"));
        assertEquals(Set.of(), destinations(start, "e7"), "not their turn");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        "rnbqkbnr/pp1ppppp/8/2p5/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
        "rnbqkbnr/pppp1ppp/8/8/3Pp3/8/PPP1PPPP/RNBQKBNR b KQkq d3 0 3",
        "r3k2r/8/8/8/8/8/8/R3K2R b Kq - 13 57",
        "8/8/8/4k3/8/8/2K5/8 w - - 99 180",
    })
    void fenIsWrittenAsItWasRead(String text) {
        assertEquals(text, fen(text).fen());
        assertEquals(fen(text), fen(text));
        assertEquals(fen(text).hashCode(), fen(text).hashCode());
    }

    @Test
    void fenMayLeaveOutTheMoveCounts() {
        assertEquals("4k3/8/8/8/8/8/8/4K2R w K - 0 1", fen(" 4k3/8/8/8/8/8/8/4K2R w K - ").fen());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "'';nothing at all",
        "4k3/8/8/8/8/8/8/4K3 w -;a field missing",
        "4k3/8/8/8/8/8/4K3 w - - 0 1;seven ranks",
        "4k3/9/8/8/8/8/8/4K3 w - - 0 1;no such number",
        "4k3/8/8/8/8/8/8/4K4 w - - 0 1;a rank too long",
        "4k3/8/8/8/8/8/8/4K2 w - - 0 1;a rank too short",
        "4k3/8/8/8/x7/8/8/4K3 w - - 0 1;no such piece",
        "8/8/8/8/8/8/8/4K3 w - - 0 1;no black king",
        "4k3/8/8/8/8/8/8/3KK3 w - - 0 1;two white kings",
        "4k2P/8/8/8/8/8/8/4K3 w - - 0 1;a pawn on the last rank",
        "4k3/8/8/8/8/PP6/PPPPPPPP/4K3 w - - 0 1;ten pawns",
        "4k3/8/8/8/8/QQ6/PPPPPPPP/4K3 w - - 0 1;a second queen with every pawn left",
        "4k3/8/8/8/8/8/8/4K3 x - - 0 1;no such side",
        "4k3/8/8/8/8/8/8/4K3 w K - 0 1;castling without a rook",
        "4k3/8/8/8/8/8/8/3K3R w K - 0 1;castling with the king moved",
        "4k3/8/8/8/8/8/8/4K2R w KK - 0 1;the same right twice",
        "4k3/8/8/8/8/8/8/4K3 w - e6 0 1;en passant without a pawn",
        "4k3/8/8/4p3/8/8/8/4K3 b - e6 0 1;en passant for the wrong side",
        "4k3/8/8/4p3/8/8/8/4K3 w - e9 0 1;en passant off the board",
        "4k3/8/8/8/8/8/8/4K3 w - - x 1;a count that is no number",
        "4k3/8/8/8/8/8/8/4K3 w - - -1 1;a negative count",
        "4k3/8/8/8/8/8/8/4K3 w - - 0 0;a zeroth move",
        "4k3/8/8/8/8/8/8/4RK2 w - - 0 1;the side not to move in check",
    })
    void fenOfNoPositionIsRefused(String text, String why) {
        assertThrows(IllegalArgumentException.class, () -> fen(text), why);
    }

    @Test
    void castlingMovesTheRookToo() {
        Position position = fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        Move kingSide = position.move(Square.of("e1"), Square.of("g1"), null).orElseThrow();
        assertTrue(kingSide.isCastling() && kingSide.isKingSideCastling());
        assertEquals(Square.of("h1"), kingSide.rookFrom());
        assertEquals(Square.of("f1"), kingSide.rookTo());
        assertEquals("r3k2r/8/8/8/8/8/8/R4RK1 b kq - 1 1", position.play(kingSide).fen());

        Position black = fen("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1");
        Move queenSide = black.move(Square.of("e8"), Square.of("c8"), null).orElseThrow();
        assertTrue(queenSide.isCastling() && !queenSide.isKingSideCastling());
        assertEquals(Square.of("a8"), queenSide.rookFrom());
        assertEquals(Square.of("d8"), queenSide.rookTo());
        assertEquals("2kr3r/8/8/8/8/8/8/R3K2R w KQ - 1 2", black.play(queenSide).fen());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1;true;true;nothing in the way",
        "4k3/8/8/8/8/8/8/R3K2R w - - 0 1;false;false;king or rooks have moved",
        "4k3/8/8/8/8/8/8/R3K2R w K - 0 1;true;false;the a-rook has moved",
        "4k3/8/8/8/4r3/8/8/R3K2R w KQ - 0 1;false;false;out of check",
        "4k3/8/8/8/5r2/8/8/R3K2R w KQ - 0 1;false;true;through f1",
        "4k3/8/8/8/6r1/8/8/R3K2R w KQ - 0 1;false;true;into g1",
        "4k3/8/8/8/3r4/8/8/R3K2R w KQ - 0 1;true;false;through d1",
        "4k3/8/8/8/2r5/8/8/R3K2R w KQ - 0 1;true;false;into c1",
        "4k3/8/8/8/1r6/8/8/R3K2R w KQ - 0 1;true;true;only the rook crosses b1",
        "4k3/8/8/8/r6r/8/8/R3K2R w KQ - 0 1;true;true;rooks may be attacked",
        "4k3/8/8/8/8/8/8/RN2K1NR w KQ - 0 1;false;false;knights in between",
        "4k3/8/8/8/8/8/6p1/R3K2R w KQ - 0 1;false;true;a pawn guards f1",
        "4k3/8/8/8/8/8/3n4/R3K2R w KQ - 0 1;false;true;a knight guards f1",
    })
    void castlingNeedsAnUnattackedWay(String text, boolean kingSide, boolean queenSide, String why) {
        Position position = fen(text);
        assertEquals(kingSide, allows(position, "e1g1"), why);
        assertEquals(queenSide, allows(position, "e1c1"), why);
        Position black = fen(BoardTest.mirrored(text));
        assertEquals(kingSide, allows(black, "e8g8"), "as Black, " + why);
        assertEquals(queenSide, allows(black, "e8c8"), "as Black, " + why);
    }

    @Test
    void castlingIsLostForGood() {
        Position position = fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        assertTrue(position.mayCastle(Side.WHITE, true) && position.mayCastle(Side.BLACK, false));
        assertEquals(
                "r3k2r/8/8/8/8/8/8/R3K2R w Q - 4 3",
                play(position, "h1h2 e8e7 h2h1 e7e8").fen(),
                "a rook and a king gone and come back");
        // the rook moves away and takes the other side's where it stands
        Position taken = play(position, "h1h8");
        assertFalse(taken.mayCastle(Side.BLACK, true) || taken.mayCastle(Side.WHITE, true));
        assertTrue(taken.mayCastle(Side.BLACK, false) && taken.mayCastle(Side.WHITE, false));
        // another rook where the first one stood does not bring the right back
        Position replaced = play(fen("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1"), "h1h5 e8e7 a1a5 e7e8 h5h1 e8e7 a5a1 e7e8");
        assertFalse(allows(replaced, "e1g1") || allows(replaced, "e1c1"));
    }

    private static Position play(Position position, String moves) {
        for (String move : moves.split(" ")) {
            position = position.play(position.parseMove(move));
        }
        return position;
    }

    @Test
    void enPassantTakesThePawnPassed() {
        Position position = play(fen("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1"), "d7d5");
        assertEquals(Square.of("d6"), position.enPassantSquare());
        Move takes = position.move(Square.of("e5"), Square.of("d6"), null).orElseThrow();
        assertTrue(takes.isEnPassant() && takes.isCapture());
        assertEquals(Piece.BLACK_PAWN, takes.captured());
        assertEquals(Square.of("d5"), takes.capturedAt());
        assertEquals("4k3/8/3P4/8/8/8/8/4K3 b - - 0 2", position.play(takes).fen());
        assertNull(play(position, "e1e2").enPassantSquare(), "only at once");
        assertFalse(allows(play(position, "e1e2 e8e7"), "e5d6"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1;true;nothing against it",
        "8/8/8/K2pP2r/8/8/8/4k3 w - d6 0 1;false;both pawns leave the rank between king and rook",
        "8/8/8/K1PpP2r/8/8/8/4k3 w - d6 0 1;true;another pawn still stands between",
        "4r1k1/8/8/3pP3/8/8/8/4K3 w - d6 0 1;false;pinned on its file",
        "6k1/8/8/b2pP3/8/8/3P4/4K3 w - d6 0 1;true;the pin is not its own",
        "6k1/6b1/8/3pP3/8/2K5/8/8 w - d6 0 1;false;pinned on a diagonal it would leave",
        "6k1/2b5/8/3pP3/8/6K1/8/8 w - d6 0 1;true;pinned on the diagonal it takes along",
        "6k1/8/8/3pP3/2K5/8/8/8 w - d6 0 1;true;takes the pawn that gives check",
        "6k1/8/8/3pP3/8/8/8/3KR2r w - d6 0 1;true;the rook is pinned and not the pawn",
        "3r2k1/8/8/3pP3/8/8/8/3K4 w - d6 0 1;true;it stays in the way on the file it goes to",
        "6k1/8/8/3pP2q/8/8/8/3K4 w - d6 0 1;false;a check from elsewhere is not answered",
    })
    void enPassantMindsTheKing(String text, boolean legal, String why) {
        Position position = fen(text);
        assertEquals(legal, allows(position, "e5d6"), why);
        assertEquals(legal, position.board.canTakeEnPassant(), why);
    }

    @Test
    void aPinnedPieceOnlyMovesAlongThePin() {
        Position position = fen("4r1k1/8/8/8/7b/8/4RN2/4K3 w - - 0 1");
        assertEquals(Set.of("e3", "e4", "e5", "e6", "e7", "e8"), destinations(position, "e2"));
        assertEquals(Set.of(), destinations(position, "f2"));
    }

    @Test
    void doubleCheckOnlyLetsTheKingMove() {
        Position position = fen("4r1k1/8/8/8/8/3n4/3Q4/4K3 w - - 0 1");
        assertTrue(position.inCheck());
        assertTrue(position.legalMoves().stream().allMatch(move -> move.piece() == Piece.WHITE_KING));
        assertEquals(Set.of("d1", "f1"), destinations(position, "e1"));
    }

    @Test
    void promotionsAreFourMovesToOneSquare() {
        Position position = fen("1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        assertEquals(8, position.legalMovesFrom(Square.of("a7")).size());
        assertEquals(Set.of("a8", "b8"), destinations(position, "a7"));
        Move queen = position.move(Square.of("a7"), Square.of("b8"), null).orElseThrow();
        assertEquals(PieceType.QUEEN, queen.promotion());
        assertEquals(Piece.WHITE_PAWN, queen.piece());
        assertEquals(Piece.WHITE_QUEEN, queen.arrives());
        assertEquals(Piece.BLACK_KNIGHT, queen.captured());
        assertTrue(queen.check() && !queen.mate());
        Move knight = position.move(Square.of("a7"), Square.of("a8"), PieceType.KNIGHT).orElseThrow();
        assertEquals("Nn2k3/8/8/8/8/8/8/4K3 b - - 0 1", position.play(knight).fen());
        assertTrue(position.move(Square.of("a7"), Square.of("a8"), PieceType.KING).isEmpty());
    }

    @Test
    void mateAndStalemateAreToldApart() {
        Position mate = fen("R5k1/5ppp/8/8/8/8/8/4K3 b - - 0 1");
        assertTrue(mate.isCheckmate() && mate.inCheck() && !mate.isStalemate());
        Position stalemate = fen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        assertTrue(stalemate.isStalemate() && !stalemate.inCheck() && !stalemate.isCheckmate());
        Move last = fen("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1").parseMove("Ra8");
        assertTrue(last.check() && last.mate());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
        "4k3/8/8/8/8/8/8/4K3;true",
        "4k3/8/8/8/8/8/8/4KB2;true",
        "4kn2/8/8/8/8/8/8/4K3;true",
        "4kb2/8/8/8/8/8/8/2B1K3;true",
        "4kb2/8/8/8/8/8/8/4KB2;false",
        "4k3/8/8/8/8/8/8/2B1KB2;false",
        "4k3/8/8/8/8/8/8/1N2K1N1;false",
        "4kn2/8/8/8/8/8/8/4KN2;false",
        "4kb2/8/8/8/8/8/8/4KN2;false",
        "4k3/8/8/8/8/8/4P3/4K3;false",
        "4k3/8/8/8/8/8/8/4K2R;false",
    })
    void tooLittleToMateWith(String pieces, boolean insufficient) {
        assertEquals(insufficient, fen(pieces + " w - - 0 1").hasInsufficientMaterial());
    }

    @Test
    void onlyMovesOfThePositionArePlayed() {
        Move e4 = Position.START.parseMove("e4");
        Position after = Position.START.play(e4);
        assertThrows(IllegalArgumentException.class, () -> after.play(e4));
        assertEquals(Position.START, fen(Fen.START), "playing on leaves a position as it was");
    }

    @Test
    void anEnPassantSquareOnlyCountsForRepetitionWhenAPawnCanUseIt() {
        Position idle = play(Position.START, "e4");
        assertEquals(Square.of("e3"), idle.enPassantSquare());
        assertTrue(idle.repeats(fen(idle.fen().replace("e3", "-"))));
        assertNotEquals(idle, fen(idle.fen().replace("e3", "-")));
        Position usable = fen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
        assertFalse(usable.repeats(fen("4k3/8/8/3pP3/8/8/8/4K3 w - - 0 1")));
        Position pinned = fen("4r1k1/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
        assertTrue(pinned.repeats(fen("4r1k1/8/8/3pP3/8/8/8/4K3 w - - 0 1")));
    }

    @Test
    void movesCannotBeChangedFromOutside() {
        List<Move> moves = Position.START.legalMoves();
        assertThrows(UnsupportedOperationException.class, moves::clear);
    }
}
