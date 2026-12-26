package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.regex.Pattern;

/** Forsyth-Edwards notation: a position in one line of text. */
final class Fen {

    static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private static final String CASTLING = "KQkq";
    private static final Pattern NUMBER = Pattern.compile("\\d{1,4}");

    private Fen() {}

    static String write(Board board) {
        StringBuilder text = new StringBuilder(72);
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                Piece piece = Piece.at(board.squares[rank * 8 + file]);
                if (piece == null) {
                    empty++;
                    continue;
                }
                if (empty > 0) {
                    text.append(empty);
                    empty = 0;
                }
                text.append(piece.letter());
            }
            if (empty > 0) {
                text.append(empty);
            }
            text.append(rank > 0 ? '/' : ' ');
        }
        text.append(board.side == Board.WHITE ? 'w' : 'b').append(' ');
        for (int i = 0; i < 4; i++) {
            if ((board.castling & 1 << i) != 0) {
                text.append(CASTLING.charAt(i));
            }
        }
        text.append(board.castling == 0 ? "- " : " ");
        text.append(board.enPassant == Board.NO_SQUARE ? "-" : Square.at(board.enPassant).toString());
        return text.append(' ').append(board.halfmoveClock).append(' ').append(board.fullmoveNumber).toString();
    }

    /**
     * Reads a position, and refuses one no game could be in as far as the rules here depend on it: they count on one
     * king each, on a side that cannot be taken in check, and on no more pieces than a game starts with.
     */
    static Board read(String fen) {
        String[] fields = fen.strip().split("\\s+");
        check(fields.length == 6 || fields.length == 4, fen, "it needs 6 fields, or 4 without the move counts");
        Board board = new Board();
        readPieces(board, fields[0], fen);
        checkPieces(board, fen);
        check(fields[1].equals("w") || fields[1].equals("b"), fen, "the side to move is w or b");
        int side = fields[1].equals("w") ? Board.WHITE : Board.BLACK;
        int castling = readCastling(board, fields[2], fen);
        int enPassant = readEnPassant(board, side, fields[3], fen);
        int halfmoves = 0;
        int fullmoves = 1;
        if (fields.length == 6) {
            check(NUMBER.matcher(fields[4]).matches() && NUMBER.matcher(fields[5]).matches(), fen,
                    "the move counts are whole numbers");
            halfmoves = Integer.parseInt(fields[4]);
            fullmoves = Integer.parseInt(fields[5]);
            check(fullmoves > 0, fen, "moves are counted from 1");
        }
        board.setState(side, castling, enPassant, halfmoves, fullmoves);
        check(!board.leftInCheck(), fen, "the side that just moved is in check");
        return board;
    }

    private static void readPieces(Board board, String field, String fen) {
        String[] ranks = field.split("/", -1);
        check(ranks.length == 8, fen, "it needs 8 ranks");
        for (int i = 0; i < 8; i++) {
            int file = 0;
            for (char letter : ranks[i].toCharArray()) {
                if (letter >= '1' && letter <= '8') {
                    file += letter - '0';
                    continue;
                }
                Piece piece = Piece.byLetter(letter);
                check(piece != null, fen, "no piece is written '" + letter + "'");
                check(file < 8, fen, "rank " + (8 - i) + " is too long");
                board.put(piece.ordinal(), (7 - i) * 8 + file++);
            }
            check(file == 8, fen, "rank " + (8 - i) + " is not 8 squares long");
        }
    }

    private static void checkPieces(Board board, String fen) {
        long ends = Attacks.RANK_1 | Attacks.RANK_1 << 56;
        for (Side side : Side.values()) {
            int first = side.ordinal() * 6;
            String name = side == Side.WHITE ? "White" : "Black";
            check(Long.bitCount(board.pieces[first + Board.KING]) == 1, fen, name + " needs one king");
            check((board.pieces[first + Board.PAWN] & ends) == 0, fen, name + " has a pawn on the first or last rank");
            int pawns = Long.bitCount(board.pieces[first + Board.PAWN]);
            int promoted = 0;
            for (int type = Board.KNIGHT; type <= Board.QUEEN; type++) {
                int atStart = type == Board.QUEEN ? 1 : 2;
                promoted += Math.max(0, Long.bitCount(board.pieces[first + type]) - atStart);
            }
            check(pawns + promoted <= 8, fen, name + " has more pieces than its pawns can have become");
        }
    }

    private static int readCastling(Board board, String field, String fen) {
        if (field.equals("-")) {
            return 0;
        }
        int rights = 0;
        for (char letter : field.toCharArray()) {
            int index = CASTLING.indexOf(letter);
            check(index >= 0 && (rights & 1 << index) == 0, fen, "castling is some of KQkq, or -");
            int side = index / 2;
            int king = side == Board.WHITE ? 4 : 60;
            int rook = index % 2 == 0 ? king + 3 : king - 4;
            check(board.squares[king] == side * 6 + Board.KING && board.squares[rook] == side * 6 + Board.ROOK, fen,
                    "castling " + letter + " needs the king and rook unmoved");
            rights |= 1 << index;
        }
        return rights;
    }

    private static int readEnPassant(Board board, int side, String field, String fen) {
        if (field.equals("-")) {
            return Board.NO_SQUARE;
        }
        int square = Square.of(field).index();
        int behind = side == Board.WHITE ? square + 8 : square - 8;
        check(square >> 3 == (side == Board.WHITE ? 5 : 2)
                        && board.squares[square] == Board.EMPTY
                        && board.squares[behind] == Board.EMPTY
                        && board.squares[square ^ 8] == (side ^ 1) * 6 + Board.PAWN,
                fen, "no pawn just passed " + field);
        return square;
    }

    private static void check(boolean good, String fen, String otherwise) {
        if (!good) {
            throw new IllegalArgumentException("not a position: \"" + fen + "\": " + otherwise);
        }
    }
}
