package com.lowdragmc.esexamples.ai_playground.chess.rules;

/**
 * Which squares a piece attacks from where it stands, as bitboards: bit n is the square with index n.
 *
 * @implNote Sliding pieces use hyperbola quintessence: subtracting the slider from the blockers on its line borrows up
 *     to the first one, and doing the same with the board flipped finds the other direction's. It needs no large tables
 *     and so no time to load. Ranks cannot be flipped by reversing bytes and are looked up.
 */
final class Attacks {

    static final long FILE_A = 0x0101010101010101L;
    static final long FILE_H = FILE_A << 7;
    static final long RANK_1 = 0xFFL;

    static final long[] KNIGHT = new long[64];
    static final long[] KING = new long[64];
    /** What a pawn takes on, by side then square. */
    static final long[][] PAWN = new long[2][64];

    private static final long[] FILE = new long[64];
    private static final long[] DIAGONAL = new long[64];
    private static final long[] ANTI_DIAGONAL = new long[64];
    /** By the rook's file and the six inner squares of its rank: the ends never block anything further. */
    private static final long[] RANK = new long[8 * 64];

    static {
        for (int square = 0; square < 64; square++) {
            int file = square & 7;
            int rank = square >> 3;
            for (int a = -2; a <= 2; a++) {
                for (int b = -2; b <= 2; b++) {
                    long target = bit(file + a, rank + b);
                    if (a * a + b * b == 5) {
                        KNIGHT[square] |= target;
                    } else if (Math.max(Math.abs(a), Math.abs(b)) == 1) {
                        KING[square] |= target;
                    }
                }
            }
            PAWN[Board.WHITE][square] = bit(file - 1, rank + 1) | bit(file + 1, rank + 1);
            PAWN[Board.BLACK][square] = bit(file - 1, rank - 1) | bit(file + 1, rank - 1);
            for (int step = -7; step <= 7; step++) {
                if (step != 0) {
                    FILE[square] |= bit(file, rank + step);
                    DIAGONAL[square] |= bit(file + step, rank + step);
                    ANTI_DIAGONAL[square] |= bit(file + step, rank - step);
                }
            }
        }
        for (int file = 0; file < 8; file++) {
            for (int inner = 0; inner < 64; inner++) {
                int occupied = inner << 1;
                long reach = 0;
                for (int to = file + 1; to < 8; to++) {
                    reach |= 1L << to;
                    if ((occupied & 1 << to) != 0) {
                        break;
                    }
                }
                for (int to = file - 1; to >= 0; to--) {
                    reach |= 1L << to;
                    if ((occupied & 1 << to) != 0) {
                        break;
                    }
                }
                RANK[file * 64 + inner] = reach;
            }
        }
    }

    private Attacks() {}

    static long bishop(int square, long occupied) {
        return line(square, occupied, DIAGONAL[square]) | line(square, occupied, ANTI_DIAGONAL[square]);
    }

    static long rook(int square, long occupied) {
        int row = square & 56;
        long rank = RANK[(square & 7) * 64 + (int) (occupied >>> row + 1 & 63)] << row;
        return rank | line(square, occupied, FILE[square]);
    }

    static long queen(int square, long occupied) {
        return bishop(square, occupied) | rook(square, occupied);
    }

    /** What the pieces of a kind attack from a square; pawns are in {@link #PAWN}, for they differ by side. */
    static long of(int type, int square, long occupied) {
        return switch (type) {
            case Board.KNIGHT -> KNIGHT[square];
            case Board.BISHOP -> bishop(square, occupied);
            case Board.ROOK -> rook(square, occupied);
            case Board.QUEEN -> queen(square, occupied);
            case Board.KING -> KING[square];
            default -> throw new IllegalArgumentException("type " + type);
        };
    }

    /** Everything a side's pawns attack together. */
    static long pawns(int side, long pawns) {
        return side == Board.WHITE
                ? (pawns & ~FILE_A) << 7 | (pawns & ~FILE_H) << 9
                : (pawns & ~FILE_A) >>> 9 | (pawns & ~FILE_H) >>> 7;
    }

    private static long line(int square, long occupied, long mask) {
        long slider = 1L << square;
        long blockers = occupied & mask;
        long up = blockers - slider;
        long down = Long.reverseBytes(Long.reverseBytes(blockers) - Long.reverseBytes(slider));
        return (up ^ down) & mask;
    }

    private static long bit(int file, int rank) {
        return Square.onBoard(file, rank) ? 1L << rank * 8 + file : 0;
    }
}
