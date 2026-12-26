package com.lowdragmc.esexamples.ai_playground.chess.rules;

/**
 * What a position is worth without looking ahead, in centipawns.
 *
 * <p>Every term is scored twice, for the middle game and for the endgame, and the two are mixed by how many pieces are
 * left: a king belongs in its corner while queens are on and in the centre once they are gone, and a mix has no moment
 * at which it changes its mind.
 */
final class Evaluation {

    /** How much of a middle game each of the twelve pieces makes; all of them together are {@link #FULL}. */
    static final int[] PHASE = {0, 1, 1, 2, 4, 0, 0, 1, 1, 2, 4, 0};

    /** Material and placement by piece * 64 + square, White's positive and Black's negative. */
    static final int[] MIDDLE = new int[12 * 64];
    static final int[] END = new int[12 * 64];

    private static final int FULL = 24;

    private static final int[] MIDDLE_VALUE = {88, 330, 345, 480, 1000, 0};
    private static final int[] END_VALUE = {108, 300, 322, 530, 960, 0};

    // The tables are as White sees the board: the eighth rank first, the a-file on the left.
    private static final int[][] MIDDLE_PLACE = {
        {
              0,   0,   0,   0,   0,   0,   0,   0,
             50,  60,  60,  70,  70,  60,  60,  50,
             14,  20,  30,  38,  38,  30,  20,  14,
              0,   6,  10,  26,  26,  10,   6,   0,
             -4,   0,   8,  22,  22,   4,  -2,  -6,
             -4,   0,   2,   6,   6,  -4,   0,  -2,
             -2,   4,   2, -14, -14,   8,   8,  -2,
              0,   0,   0,   0,   0,   0,   0,   0,
        },
        {
            -80, -40, -25, -20, -20, -25, -40, -80,
            -35, -15,   8,  12,  12,   8, -15, -35,
            -15,  10,  24,  32,  32,  24,  10, -15,
             -8,  12,  24,  34,  34,  24,  12,  -8,
            -10,   4,  18,  22,  22,  18,   4, -10,
            -18,   0,  12,  14,  14,  14,   0, -18,
            -30, -18,   0,   4,   4,   0, -18, -30,
            -60, -22, -20, -14, -14, -20, -22, -60,
        },
        {
            -20,  -8, -12, -14, -14, -12,  -8, -20,
            -14,   4,   2,   0,   0,   2,   4, -14,
             -4,   8,  12,  12,  12,  12,   8,  -4,
             -4,   8,  12,  22,  22,  12,   8,  -4,
             -2,   8,  14,  20,  20,  12,   8,  -2,
              0,  12,  12,  10,  10,  12,  12,   0,
              2,  16,   6,   6,   6,   6,  18,   2,
            -16,  -6, -10,  -8,  -8, -10,  -6, -16,
        },
        {
              6,   8,  10,  12,  12,  10,   8,   6,
             14,  18,  22,  24,  24,  22,  18,  14,
             -2,   4,   6,   8,   8,   6,   4,  -2,
             -6,   0,   2,   4,   4,   2,   0,  -6,
            -10,  -4,  -2,   2,   2,  -2,  -4, -10,
            -12,  -4,  -2,   0,   0,  -2,  -4, -12,
            -14,  -6,   0,   2,   2,   0,  -6, -16,
             -8,  -2,   6,  12,  12,   8,  -4, -10,
        },
        {
            -10,   0,   6,  10,  10,   8,   6,   2,
             -8, -14,   2,   4,   6,  12,   8,  12,
             -4,  -2,   4,   8,  14,  18,  16,  14,
             -8,  -6,   0,   2,   4,   6,   4,   0,
             -6,  -2,  -2,   0,   0,   2,   2,  -2,
             -8,   2,  -2,   0,   0,   2,   6,  -2,
            -14,  -4,   6,   4,   6,   4,  -4, -10,
             -8, -10,  -4,   6,  -4, -12, -14, -20,
        },
        {
            -60, -60, -60, -60, -60, -60, -60, -60,
            -50, -50, -55, -60, -60, -55, -50, -50,
            -45, -50, -55, -60, -60, -55, -50, -45,
            -40, -45, -50, -55, -55, -50, -45, -40,
            -30, -35, -42, -50, -50, -42, -35, -30,
            -16, -20, -30, -38, -38, -30, -20, -16,
              8,   8,  -8, -24, -24, -14,   8,  10,
             20,  30,  14, -10,   0,  -6,  34,  22,
        },
    };

    private static final int[][] END_PLACE = {
        {
              0,   0,   0,   0,   0,   0,   0,   0,
             60,  58,  54,  50,  50,  54,  58,  60,
             36,  34,  30,  26,  26,  30,  34,  36,
             18,  16,  12,   8,   8,  12,  16,  18,
              8,   6,   2,   0,   0,   2,   6,   8,
              2,   2,   0,   0,   0,   0,   2,   2,
              4,   4,   4,   4,   4,   4,   4,   4,
              0,   0,   0,   0,   0,   0,   0,   0,
        },
        {
            -50, -30, -18, -14, -14, -18, -30, -50,
            -28, -12,  -4,   2,   2,  -4, -12, -28,
            -16,  -2,  10,  14,  14,  10,  -2, -16,
            -10,   4,  16,  22,  22,  16,   4, -10,
            -10,   4,  16,  22,  22,  16,   4, -10,
            -16,  -2,   8,  14,  14,   8,  -2, -16,
            -28, -14,  -6,   0,   0,  -6, -14, -28,
            -46, -32, -20, -16, -16, -20, -32, -46,
        },
        {
            -14, -10,  -8,  -6,  -6,  -8, -10, -14,
             -8,  -2,   0,   0,   0,   0,  -2,  -8,
             -2,   2,   4,   4,   4,   4,   2,  -2,
             -2,   4,   8,  10,  10,   8,   4,  -2,
             -4,   2,   8,  10,  10,   8,   2,  -4,
             -6,   0,   4,   6,   6,   4,   0,  -6,
            -10,  -6,  -2,   0,   0,  -2,  -6, -10,
            -14,  -8, -10,  -4,  -4, -10,  -8, -14,
        },
        {
              8,  10,  10,  10,  10,  10,  10,   8,
             10,  12,  12,  12,  12,  12,  12,  10,
              6,   6,   6,   6,   6,   6,   6,   6,
              4,   4,   4,   4,   4,   4,   4,   4,
              2,   2,   2,   0,   0,   2,   2,   2,
             -4,  -2,  -4,  -4,  -4,  -4,  -2,  -4,
             -6,  -4,  -2,  -2,  -2,  -2,  -4,  -6,
             -6,  -2,   0,  -2,  -2,  -2,  -2, -10,
        },
        {
            -10,   4,   8,  12,  12,   8,   6,   4,
            -10,   6,  12,  20,  24,  16,  10,   2,
             -8,   4,  12,  24,  26,  18,  12,   6,
              0,  10,  14,  26,  28,  20,  18,  12,
             -8,   8,  10,  22,  20,  16,  12,   6,
            -10,  -8,   6,   4,   4,   8,   4,   0,
            -14, -12, -12,  -6,  -6, -14, -18, -20,
            -20, -18, -14, -18,  -8, -18, -18, -28,
        },
        {
            -60, -36, -22, -16, -16, -22, -36, -60,
            -28,  -4,   8,  12,  12,   8,  -4, -28,
            -12,  12,  24,  28,  28,  24,  12, -12,
            -16,  10,  26,  32,  32,  26,  10, -16,
            -22,   2,  20,  28,  28,  20,   2, -22,
            -24,  -4,  10,  18,  18,  10,  -4, -24,
            -32, -12,   0,   6,   6,   0, -12, -32,
            -56, -36, -24, -20, -24, -20, -36, -56,
        },
    };

    /** How many squares a piece reaches when it is neither well nor badly placed, and what each one more is worth. */
    private static final int[] USUAL_REACH = {0, 4, 6, 7, 13, 0};
    private static final int[] MIDDLE_REACH = {0, 4, 4, 2, 1, 0};
    private static final int[] END_REACH = {0, 4, 4, 4, 3, 0};

    /** How dangerous a piece is for each square next to the enemy king it attacks. */
    private static final int[] MENACE = {0, 3, 3, 4, 6, 0};

    /** What a passed pawn is worth by how many ranks it has come. */
    private static final int[] MIDDLE_PASSED = {0, 0, 4, 8, 22, 48, 80, 0};
    private static final int[] END_PASSED = {0, 8, 14, 30, 56, 98, 150, 0};

    private static final int TEMPO = 12;

    /** By side, the squares ahead on a square's own file and the files beside it: where enemy pawns stop a pawn. */
    private static final long[][] AHEAD = new long[2][64];
    /** The two ranks of those next to the square: where a king wants its pawns. */
    private static final long[][] SHELTER = new long[2][64];
    private static final long[] FILES_BESIDE = new long[8];

    static {
        for (int type = 0; type < 6; type++) {
            for (int square = 0; square < 64; square++) {
                int seen = square ^ 56;
                int middle = MIDDLE_VALUE[type] + MIDDLE_PLACE[type][seen];
                int end = END_VALUE[type] + END_PLACE[type][seen];
                MIDDLE[type * 64 + square] = middle;
                END[type * 64 + square] = end;
                MIDDLE[(6 + type) * 64 + seen] = -middle;
                END[(6 + type) * 64 + seen] = -end;
            }
        }
        for (int file = 0; file < 8; file++) {
            FILES_BESIDE[file] =
                    (file > 0 ? Attacks.FILE_A << file - 1 : 0) | (file < 7 ? Attacks.FILE_A << file + 1 : 0);
        }
        for (int square = 0; square < 64; square++) {
            long files = FILES_BESIDE[square & 7] | Attacks.FILE_A << (square & 7);
            int rank = square >> 3;
            AHEAD[Board.WHITE][square] = rank == 7 ? 0 : files & -1L << (rank + 1) * 8;
            AHEAD[Board.BLACK][square] = files & (1L << rank * 8) - 1;
            for (int step = 1; step <= 2; step++) {
                SHELTER[Board.WHITE][square] |= rank + step > 7 ? 0 : files & Attacks.RANK_1 << (rank + step) * 8;
                SHELTER[Board.BLACK][square] |= rank - step < 0 ? 0 : files & Attacks.RANK_1 << (rank - step) * 8;
            }
        }
    }

    private int middle;
    private int end;

    /** The position's worth to the side to move. */
    int of(Board board) {
        middle = board.middleScore;
        end = board.endScore;
        side(board, Board.WHITE, 1);
        side(board, Board.BLACK, -1);
        int phase = Math.min(FULL, board.phase);
        int score = (middle * phase + end * (FULL - phase)) / FULL;
        score = towardsMate(board, score);
        // progress is worth more than shuffling on the way to a draw by the fifty-move rule
        score = score * (200 - Math.min(100, board.halfmoveClock)) / 200;
        return (board.side == Board.WHITE ? score : -score) + TEMPO;
    }

    private void add(int sign, int middle, int end) {
        this.middle += sign * middle;
        this.end += sign * end;
    }

    private void side(Board board, int side, int sign) {
        int first = side * 6;
        int enemy = side ^ 1;
        long occupied = board.occupied();
        long pawns = board.pieces[first + Board.PAWN];
        long enemyPawns = board.pieces[enemy * 6 + Board.PAWN];
        long reachable = ~(board.sides[side] | Attacks.pawns(enemy, enemyPawns));
        int enemyKing = board.kingSquare(enemy);
        long around = Attacks.KING[enemyKing] | 1L << enemyKing;
        int menace = 0;
        int menacing = 0;

        for (int type = Board.KNIGHT; type <= Board.QUEEN; type++) {
            for (long from = board.pieces[first + type]; from != 0; from &= from - 1) {
                int square = Long.numberOfTrailingZeros(from);
                long attacks = Attacks.of(type, square, occupied);
                int reach = Long.bitCount(attacks & reachable) - USUAL_REACH[type];
                add(sign, reach * MIDDLE_REACH[type], reach * END_REACH[type]);
                int near = Long.bitCount(attacks & around);
                if (near > 0) {
                    menacing++;
                    menace += near * MENACE[type];
                }
                if (type == Board.ROOK) {
                    long file = Attacks.FILE_A << (square & 7);
                    if ((file & pawns) == 0) {
                        boolean open = (file & enemyPawns) == 0;
                        add(sign, open ? 24 : 12, open ? 10 : 6);
                    }
                }
            }
        }
        // one piece near a king is a visit; several together are an attack, and it grows faster than their number
        if (menacing > 1) {
            add(sign, Math.min(320, menace * menace / 6), Math.min(40, menace));
        }
        if (Long.bitCount(board.pieces[first + Board.BISHOP]) > 1) {
            add(sign, 26, 44);
        }
        pawns(board, side, sign, pawns, enemyPawns);
        shelter(board.kingSquare(side), side, sign, pawns, enemyPawns);
    }

    private void pawns(Board board, int side, int sign, long pawns, long enemyPawns) {
        long guarded = Attacks.pawns(side, pawns);
        for (long from = pawns; from != 0; from &= from - 1) {
            int square = Long.numberOfTrailingZeros(from);
            int file = square & 7;
            long ahead = AHEAD[side][square];
            long ownFile = Attacks.FILE_A << file;
            if ((pawns & ahead & ownFile) != 0) {
                add(sign, -8, -18);
            }
            if ((pawns & FILES_BESIDE[file]) == 0) {
                add(sign, -12, -12);
            }
            boolean protectedByPawn = (guarded & 1L << square) != 0;
            if (protectedByPawn) {
                add(sign, 6, 4);
            }
            if ((enemyPawns & ahead) == 0 && (pawns & ahead & ownFile) == 0) {
                passed(board, side, sign, square, protectedByPawn);
            }
        }
    }

    private void passed(Board board, int side, int sign, int square, boolean protectedByPawn) {
        int come = side == Board.WHITE ? square >> 3 : 7 - (square >> 3);
        int next = side == Board.WHITE ? square + 8 : square - 8;
        int worth = END_PASSED[come];
        if (board.squares[next] != Board.EMPTY) {
            worth = worth * 3 / 5;
        }
        if (protectedByPawn) {
            worth = worth * 6 / 5;
        }
        // in an endgame it runs or falls by which king gets there
        int kings = distance(board.kingSquare(side ^ 1), next) * 5 - distance(board.kingSquare(side), next) * 3;
        add(sign, MIDDLE_PASSED[come], worth + kings * Math.max(0, come - 2) / 2);
    }

    /** The pawns in front of a king: with queens on, a file without one is a door. */
    private void shelter(int king, int side, int sign, long pawns, long enemyPawns) {
        int file = king & 7;
        long ahead = AHEAD[side][king];
        long near = SHELTER[side][king];
        for (int f = Math.max(0, file - 1); f <= Math.min(7, file + 1); f++) {
            long column = Attacks.FILE_A << f;
            if ((pawns & near & column) != 0) {
                add(sign, 9, 0);
            } else if ((pawns & ahead & column) == 0) {
                add(sign, (enemyPawns & column) == 0 ? -26 : -16, 0);
            }
        }
    }

    /**
     * Bends the score for endings a count of pieces misjudges: without a pawn, a lead of one minor piece does not win,
     * and a lead that does wins by driving the bare king to the edge with the own king close behind.
     */
    private static int towardsMate(Board board, int score) {
        int ahead = score > 0 ? Board.WHITE : Board.BLACK;
        if (board.pieces[ahead * 6 + Board.PAWN] != 0) {
            return score;
        }
        int behind = ahead ^ 1;
        int lead = pieceValue(board, ahead) - pieceValue(board, behind);
        if (lead < 400 || onlyKnights(board, ahead)) {
            return score / 4;
        }
        if (board.pieces[behind * 6 + Board.PAWN] != 0 || pieceValue(board, behind) > 350) {
            return score;
        }
        int king = board.kingSquare(behind);
        int file = king & 7;
        int rank = king >> 3;
        int fromCentre = Math.max(3 - file, file - 4) + Math.max(3 - rank, rank - 4);
        int drive = 14 * fromCentre + 6 * (7 - distance(king, board.kingSquare(ahead)));
        if (board.pieces[ahead * 6 + Board.ROOK] == 0 && board.pieces[ahead * 6 + Board.QUEEN] == 0) {
            drive += towardsBishopsCorner(board, ahead, king);
        }
        return ahead == Board.WHITE ? score + drive : score - drive;
    }

    /** Two knights cannot force mate, though a series of blunders can end in it. */
    private static boolean onlyKnights(Board board, int side) {
        int first = side * 6;
        long others = board.pieces[first + Board.BISHOP] | board.pieces[first + Board.ROOK]
                | board.pieces[first + Board.QUEEN];
        return others == 0 && Long.bitCount(board.pieces[first + Board.KNIGHT]) < 3;
    }

    /** A bishop and a knight only mate in a corner of the bishop's colour. */
    private static int towardsBishopsCorner(Board board, int ahead, int king) {
        long bishops = board.pieces[ahead * 6 + Board.BISHOP];
        if (Long.bitCount(bishops) != 1 || board.pieces[ahead * 6 + Board.KNIGHT] == 0) {
            return 0;
        }
        boolean light = Square.at(Long.numberOfTrailingZeros(bishops)).light();
        int first = light ? 7 : 0;
        int second = light ? 56 : 63;
        int away = Math.min(steps(king, first), steps(king, second));
        return 12 * (14 - away);
    }

    private static int pieceValue(Board board, int side) {
        int value = 0;
        for (int type = Board.KNIGHT; type <= Board.QUEEN; type++) {
            value += Long.bitCount(board.pieces[side * 6 + type]) * END_VALUE[type];
        }
        return value;
    }

    /** How many moves a king needs between two squares. */
    private static int distance(int a, int b) {
        return Math.max(Math.abs((a & 7) - (b & 7)), Math.abs((a >> 3) - (b >> 3)));
    }

    private static int steps(int a, int b) {
        return Math.abs((a & 7) - (b & 7)) + Math.abs((a >> 3) - (b >> 3));
    }
}
