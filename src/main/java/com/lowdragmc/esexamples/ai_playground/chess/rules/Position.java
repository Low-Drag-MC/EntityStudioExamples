package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/**
 * The board between two moves: the pieces, whose turn it is and what the rules remember of the moves before. It never
 * changes, so any thread may read it; playing a move gives the next one.
 *
 * <p>What depends on more than one position, repetition and who has won, is {@link Game}'s to say.
 */
public final class Position {

    /** The one every game starts from. */
    public static final Position START = fromFen(Fen.START);

    private static final Pattern COORDINATES = Pattern.compile("([a-h][1-8])-?([a-h][1-8])=?([QRBNqrbn])?");
    private static final Pattern SAN =
            Pattern.compile("([KQRBN])?([a-h])?([1-8])?x?([a-h][1-8])=?([QRBNqrbn])?");

    /** Never played on: whoever needs to try a move copies it first. */
    final Board board;

    /** Worked out when first asked for. Two threads may both do so and come to equal lists. */
    private @Nullable List<Move> legalMoves;

    Position(Board board) {
        this.board = board;
    }

    /**
     * The position a line of Forsyth-Edwards notation describes. The two move counts at its end may be left out.
     *
     * @throws IllegalArgumentException if it describes none, saying why
     */
    public static Position fromFen(String fen) {
        return new Position(Fen.read(fen));
    }

    public String fen() {
        return Fen.write(board);
    }

    public Side sideToMove() {
        return board.side == Board.WHITE ? Side.WHITE : Side.BLACK;
    }

    /** Who stands on a square, or null. */
    public @Nullable Piece pieceAt(Square square) {
        return Piece.at(board.squares[square.index()]);
    }

    /** Every piece by its square, from a1 to h8. */
    public Map<Square, Piece> pieces() {
        Map<Square, Piece> pieces = new LinkedHashMap<>();
        for (Square square : Square.values()) {
            Piece piece = pieceAt(square);
            if (piece != null) {
                pieces.put(square, piece);
            }
        }
        return pieces;
    }

    public Square kingSquare(Side side) {
        return Square.at(board.kingSquare(side.ordinal()));
    }

    /**
     * Whether a side's king and that rook have not moved, so that it may castle once nothing is in the way.
     *
     * @param kingSide with the h-file's rook rather than the a-file's
     */
    public boolean mayCastle(Side side, boolean kingSide) {
        return (board.castling & 1 << side.ordinal() * 2 + (kingSide ? 0 : 1)) != 0;
    }

    /** The square a pawn passed over with the last move, whether or not a pawn can take it there, or null. */
    public @Nullable Square enPassantSquare() {
        return board.enPassant == Board.NO_SQUARE ? null : Square.at(board.enPassant);
    }

    /** Moves by either side since a pawn moved or a piece was taken. */
    public int halfmoveClock() {
        return board.halfmoveClock;
    }

    /** Counts from 1 and goes up after each of Black's moves. */
    public int fullmoveNumber() {
        return board.fullmoveNumber;
    }

    /** Whether the side to move is in check. */
    public boolean inCheck() {
        return board.inCheck();
    }

    public boolean isCheckmate() {
        return inCheck() && legalMoves().isEmpty();
    }

    public boolean isStalemate() {
        return !inCheck() && legalMoves().isEmpty();
    }

    /** Whether too little is left for either side to be mated, however badly the other plays. */
    public boolean hasInsufficientMaterial() {
        return board.insufficientMaterial();
    }

    /** Whether the squares attacked by a side include this one. */
    public boolean isAttacked(Square square, Side by) {
        return board.attacked(square.index(), by.ordinal());
    }

    /** Every move the side to move may make. A promotion is four moves, one for each piece to choose. */
    public List<Move> legalMoves() {
        List<Move> moves = legalMoves;
        if (moves == null) {
            Board scratch = new Board(board);
            int[] codes = new int[Board.MAX_MOVES];
            int count = scratch.generate(codes, false);
            List<Move> found = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                if (scratch.legal(codes[i])) {
                    found.add(describe(scratch, codes[i]));
                }
            }
            moves = List.copyOf(found);
            legalMoves = moves;
        }
        return moves;
    }

    public List<Move> legalMovesFrom(Square from) {
        return legalMoves().stream().filter(move -> move.from().equals(from)).toList();
    }

    /** Where the piece on a square may go, each square once: what to light up when it is picked. */
    public List<Square> destinations(Square from) {
        return legalMovesFrom(from).stream().map(Move::to).distinct().toList();
    }

    /**
     * The legal move between two squares, if there is one.
     *
     * @param promotion what a pawn reaching the last rank becomes; null makes it a queen, and any other move ignores it
     */
    public Optional<Move> move(Square from, Square to, @Nullable PieceType promotion) {
        PieceType wanted = promotion == null ? PieceType.QUEEN : promotion;
        return legalMovesFrom(from).stream()
                .filter(move -> move.to().equals(to) && (!move.isPromotion() || move.promotion() == wanted))
                .findFirst();
    }

    /**
     * The legal move a text means, in coordinates ("e2e4", "e7e8q") or as score sheets write it ("Nf3", "exd8=Q+",
     * "O-O"). Marks for check, mate and comment may be missing or wrong, and more may be said of where the piece comes
     * from than is needed.
     *
     * @throws IllegalArgumentException if it means none, or could mean several
     */
    public Move parseMove(String text) {
        String bare = text.replace("e.p.", "").strip().replaceAll("[+#!?]+$", "");
        List<Move> meant = matching(bare);
        if (meant.isEmpty()) {
            throw new IllegalArgumentException("no legal move \"" + text + "\" in " + fen());
        }
        if (meant.size() > 1) {
            throw new IllegalArgumentException("\"" + text + "\" could be any of " + meant + " in " + fen());
        }
        return meant.getFirst();
    }

    private List<Move> matching(String text) {
        String castling = text.replace('0', 'O');
        if (castling.equals("O-O") || castling.equals("O-O-O")) {
            boolean kingSide = castling.length() == 3;
            return legalMoves().stream()
                    .filter(move -> move.isCastling() && move.isKingSideCastling() == kingSide)
                    .toList();
        }
        Matcher coordinates = COORDINATES.matcher(text);
        if (coordinates.matches()) {
            Square from = Square.of(coordinates.group(1));
            Square to = Square.of(coordinates.group(2));
            return legalMovesFrom(from).stream()
                    .filter(move -> move.to().equals(to) && promotes(move, coordinates.group(3)))
                    .toList();
        }
        Matcher san = SAN.matcher(text);
        if (!san.matches()) {
            return List.of();
        }
        PieceType type = san.group(1) == null ? PieceType.PAWN : PieceType.byLetter(san.group(1).charAt(0));
        Square to = Square.of(san.group(4));
        return legalMoves().stream()
                .filter(move -> move.piece().type() == type
                        && move.to().equals(to)
                        && (san.group(2) == null || move.from().file() == san.group(2).charAt(0) - 'a')
                        && (san.group(3) == null || move.from().rank() == san.group(3).charAt(0) - '1')
                        && promotes(move, san.group(5)))
                .toList();
    }

    /** Whether a move's promotion is the one a text names; a promotion it does not name could be any. */
    private static boolean promotes(Move move, @Nullable String letter) {
        return letter == null || move.promotion() == PieceType.byLetter(letter.charAt(0));
    }

    /** How a score sheet writes a legal move of this position: "Nbd7", "exd6", "O-O", "e8=Q#". */
    public String san(Move move) {
        require(move);
        StringBuilder text = new StringBuilder(8);
        PieceType type = move.piece().type();
        if (move.isCastling()) {
            text.append(move.isKingSideCastling() ? "O-O" : "O-O-O");
        } else {
            if (type != PieceType.PAWN) {
                text.append(type.letter()).append(whichOne(move));
            } else if (move.isCapture()) {
                text.append(move.from().toString().charAt(0));
            }
            if (move.isCapture()) {
                text.append('x');
            }
            text.append(move.to());
            if (move.promotion() != null) {
                text.append('=').append(move.promotion().letter());
            }
        }
        if (move.check()) {
            text.append(move.mate() ? '#' : '+');
        }
        return text.toString();
    }

    /** The file, else the rank, else the square a piece comes from, if another of its kind could go there too. */
    private String whichOne(Move move) {
        List<Square> others = legalMoves().stream()
                .filter(other -> other.piece() == move.piece()
                        && other.to().equals(move.to())
                        && !other.from().equals(move.from()))
                .map(Move::from)
                .toList();
        String from = move.from().toString();
        if (others.isEmpty()) {
            return "";
        }
        if (others.stream().noneMatch(other -> other.file() == move.from().file())) {
            return from.substring(0, 1);
        }
        return others.stream().noneMatch(other -> other.rank() == move.from().rank()) ? from.substring(1) : from;
    }

    /**
     * The position after a move.
     *
     * @throws IllegalArgumentException if it is not legal here
     */
    public Position play(Move move) {
        require(move);
        return after(code(move));
    }

    Position after(int code) {
        Board next = new Board(board);
        next.make(code);
        return new Position(next);
    }

    /**
     * Whether the rules count this as the same position as another: the same pieces on the same squares, the same side
     * to move and the same moves open to both, whatever the move counts say.
     */
    public boolean repeats(Position other) {
        return board.key == other.board.key
                && board.side == other.board.side
                && board.castling == other.board.castling
                && Arrays.equals(board.squares, other.board.squares);
    }

    /** The move a number of {@link Board#generate} stands for here. */
    Move describe(int code) {
        return describe(new Board(board), code);
    }

    private static Move describe(Board board, int code) {
        int captured = Board.captured(code);
        int promotion = Board.promotion(code);
        boolean castles = (code & Board.CASTLING) != 0;
        board.make(code);
        boolean check = board.inCheck();
        boolean mate = check && !board.hasLegalMove();
        board.unmake(code);
        return new Move(
                Square.at(Board.from(code)),
                Square.at(Board.to(code)),
                Piece.at(Board.moved(code)),
                Piece.at(captured),
                captured == Board.EMPTY ? null : Square.at(Board.capturedAt(code)),
                promotion == 0 ? null : PieceType.at(promotion),
                castles ? Square.at(Board.rookFrom(code)) : null,
                castles ? Square.at(Board.rookTo(code)) : null,
                check,
                mate);
    }

    private int code(Move move) {
        int[] codes = new int[Board.MAX_MOVES];
        int count = board.generate(codes, false);
        int promotion = move.promotion() == null ? 0 : move.promotion().ordinal();
        for (int i = 0; i < count; i++) {
            if (Board.from(codes[i]) == move.from().index()
                    && Board.to(codes[i]) == move.to().index()
                    && Board.promotion(codes[i]) == promotion) {
                return codes[i];
            }
        }
        throw new IllegalStateException("a legal move the board does not know: " + move);
    }

    private void require(Move move) {
        if (!legalMoves().contains(move)) {
            throw new IllegalArgumentException("not a legal move: " + move + " in " + fen());
        }
    }

    /** Whether the other is this position down to its move counts. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Position position && fen().equals(position.fen());
    }

    @Override
    public int hashCode() {
        return Long.hashCode(board.key);
    }

    /** Its {@link #fen}. */
    @Override
    public String toString() {
        return fen();
    }
}
