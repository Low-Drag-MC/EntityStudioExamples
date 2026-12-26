package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * The board the rules and the search work on: it plays and takes back moves in place, and speaks in ints and bitboards
 * where {@link Position} speaks in squares and pieces. Everything outside this package goes through that.
 *
 * <p>A move is one int: see {@link #from}, {@link #to}, {@link #promotion}, {@link #moved}, {@link #captured} and the
 * three flags. Pieces are numbered as {@link Piece} orders them.
 */
final class Board {

    static final int WHITE = 0;
    static final int BLACK = 1;

    static final int PAWN = 0;
    static final int KNIGHT = 1;
    static final int BISHOP = 2;
    static final int ROOK = 3;
    static final int QUEEN = 4;
    static final int KING = 5;

    /** The piece number of a square nobody stands on. */
    static final int EMPTY = 12;

    static final int NO_SQUARE = -1;

    static final int WHITE_KING_SIDE = 1;
    static final int WHITE_QUEEN_SIDE = 2;
    static final int BLACK_KING_SIDE = 4;
    static final int BLACK_QUEEN_SIDE = 8;

    static final int EN_PASSANT = 1 << 15;
    static final int CASTLING = 1 << 16;
    static final int DOUBLE_STEP = 1 << 17;

    /** Room for the moves of any position the rules can reach; the most known is 218. */
    static final int MAX_MOVES = 256;

    /** What an exchange counts each kind of piece as. A king is worth more than anything it could take. */
    private static final int[] EXCHANGE_VALUE = {100, 320, 330, 500, 950, 20000};

    private static final long[] PIECE_KEYS = new long[13 * 64];
    private static final long[] CASTLING_KEYS = new long[16];
    private static final long[] EN_PASSANT_KEYS = new long[8];
    private static final long BLACK_KEY;
    /** The castling rights that outlive a move from or to a square. */
    private static final int[] RIGHTS_KEPT = new int[64];

    static {
        SplittableRandom random = new SplittableRandom(0x4d5f1c7a2b3e9681L);
        for (int i = 0; i < 12 * 64; i++) {
            PIECE_KEYS[i] = random.nextLong();
        }
        for (int i = 1; i < 16; i++) {
            CASTLING_KEYS[i] = random.nextLong();
        }
        for (int i = 0; i < 8; i++) {
            EN_PASSANT_KEYS[i] = random.nextLong();
        }
        BLACK_KEY = random.nextLong();
        Arrays.fill(RIGHTS_KEPT, 15);
        RIGHTS_KEPT[0] = 15 & ~WHITE_QUEEN_SIDE;
        RIGHTS_KEPT[4] = 15 & ~(WHITE_KING_SIDE | WHITE_QUEEN_SIDE);
        RIGHTS_KEPT[7] = 15 & ~WHITE_KING_SIDE;
        RIGHTS_KEPT[56] = 15 & ~BLACK_QUEEN_SIDE;
        RIGHTS_KEPT[60] = 15 & ~(BLACK_KING_SIDE | BLACK_QUEEN_SIDE);
        RIGHTS_KEPT[63] = 15 & ~BLACK_KING_SIDE;
    }

    /** Where each of the twelve pieces stands. */
    final long[] pieces = new long[12];
    /** Where each side's pieces stand. */
    final long[] sides = new long[2];
    /** The piece on each square, or {@link #EMPTY}. */
    final byte[] squares = new byte[64];

    int side = WHITE;
    int castling;
    /** The square passed over by the pawn that just made a double step, or {@link #NO_SQUARE}. */
    int enPassant = NO_SQUARE;
    int halfmoveClock;
    int fullmoveNumber = 1;
    /**
     * A hash of what makes two positions the same for the repetition rule. The en passant square is only in it when a
     * pawn can legally take there: otherwise the same moves are possible with and without it.
     */
    long key;

    /** Material and piece placement, White's less Black's, for the middle game and the endgame. */
    int middleScore;
    int endScore;
    /** The pieces left, counted as {@link Evaluation#PHASE} does. */
    int phase;

    private long enPassantKey;

    private long[] pastKeys = {};
    private int[] pastStates = {};
    /** How many moves back this board knows. */
    private int past;

    Board() {
        Arrays.fill(squares, (byte) EMPTY);
    }

    /** A copy that has forgotten the moves leading here. */
    Board(Board other) {
        System.arraycopy(other.pieces, 0, pieces, 0, 12);
        System.arraycopy(other.sides, 0, sides, 0, 2);
        System.arraycopy(other.squares, 0, squares, 0, 64);
        side = other.side;
        castling = other.castling;
        enPassant = other.enPassant;
        halfmoveClock = other.halfmoveClock;
        fullmoveNumber = other.fullmoveNumber;
        key = other.key;
        middleScore = other.middleScore;
        endScore = other.endScore;
        phase = other.phase;
        enPassantKey = other.enPassantKey;
    }

    /** A copy that knows the keys of the positions before it, oldest first, so {@link #repeated} sees them. */
    Board(Board other, long[] keysBefore) {
        this(other);
        past = keysBefore.length;
        pastKeys = Arrays.copyOf(keysBefore, past + 64);
        pastStates = new int[past + 64];
    }

    static int from(int move) {
        return move & 63;
    }

    static int to(int move) {
        return move >> 6 & 63;
    }

    /** The kind of piece a pawn becomes, or 0, for none becomes a pawn. */
    static int promotion(int move) {
        return move >> 12 & 7;
    }

    static int moved(int move) {
        return move >> 18 & 15;
    }

    /** The piece taken, or {@link #EMPTY}. */
    static int captured(int move) {
        return move >> 22 & 15;
    }

    /** Whether it takes or makes a queen, so that it can change who is ahead at once. */
    static boolean noisy(int move) {
        return captured(move) != EMPTY || promotion(move) == QUEEN;
    }

    private static int move(int from, int to, int piece, int captured) {
        return from | to << 6 | piece << 18 | captured << 22;
    }

    /** The square a move's captured piece stands on. */
    static int capturedAt(int move) {
        return (move & EN_PASSANT) == 0 ? to(move) : to(move) ^ 8;
    }

    /** Where the rook of a castling move stands. */
    static int rookFrom(int move) {
        return to(move) > from(move) ? from(move) + 3 : from(move) - 4;
    }

    static int rookTo(int move) {
        return from(move) + to(move) >> 1;
    }

    int kingSquare(int side) {
        return Long.numberOfTrailingZeros(pieces[side * 6 + KING]);
    }

    long occupied() {
        return sides[WHITE] | sides[BLACK];
    }

    /** Whether the side to move has a piece besides its king and pawns. */
    boolean hasPieces() {
        return (sides[side] & ~pieces[side * 6 + PAWN] & ~pieces[side * 6 + KING]) != 0;
    }

    void put(int piece, int square) {
        long bit = 1L << square;
        pieces[piece] |= bit;
        sides[piece < 6 ? WHITE : BLACK] |= bit;
        squares[square] = (byte) piece;
        int index = piece << 6 | square;
        key ^= PIECE_KEYS[index];
        middleScore += Evaluation.MIDDLE[index];
        endScore += Evaluation.END[index];
        phase += Evaluation.PHASE[piece];
    }

    private void remove(int piece, int square) {
        long bit = 1L << square;
        pieces[piece] ^= bit;
        sides[piece < 6 ? WHITE : BLACK] ^= bit;
        squares[square] = EMPTY;
        int index = piece << 6 | square;
        key ^= PIECE_KEYS[index];
        middleScore -= Evaluation.MIDDLE[index];
        endScore -= Evaluation.END[index];
        phase -= Evaluation.PHASE[piece];
    }

    /** Sets what is not a piece, once all of those are {@link #put}. */
    void setState(int side, int castling, int enPassant, int halfmoveClock, int fullmoveNumber) {
        this.side = side;
        this.castling = castling;
        this.enPassant = enPassant;
        this.halfmoveClock = halfmoveClock;
        this.fullmoveNumber = fullmoveNumber;
        key ^= CASTLING_KEYS[castling];
        if (side == BLACK) {
            key ^= BLACK_KEY;
        }
        keyEnPassant();
    }

    /** Plays a move of {@link #generate}, legal or not: {@link #leftInCheck} tells which it was. */
    void make(int move) {
        remember();
        int from = from(move);
        int to = to(move);
        int piece = moved(move);
        int captured = captured(move);
        int promotion = promotion(move);
        int us = side;

        halfmoveClock++;
        if (captured != EMPTY) {
            remove(captured, capturedAt(move));
            halfmoveClock = 0;
        }
        remove(piece, from);
        put(promotion == 0 ? piece : us * 6 + promotion, to);
        if (piece == us * 6 + PAWN) {
            halfmoveClock = 0;
        }
        if ((move & CASTLING) != 0) {
            remove(us * 6 + ROOK, rookFrom(move));
            put(us * 6 + ROOK, rookTo(move));
        }
        int kept = castling & RIGHTS_KEPT[from] & RIGHTS_KEPT[to];
        if (kept != castling) {
            key ^= CASTLING_KEYS[castling] ^ CASTLING_KEYS[kept];
            castling = kept;
        }
        fullmoveNumber += us;
        side = us ^ 1;
        key ^= enPassantKey ^ BLACK_KEY;
        enPassantKey = 0;
        enPassant = NO_SQUARE;
        if ((move & DOUBLE_STEP) != 0) {
            enPassant = from + to >> 1;
            keyEnPassant();
        }
    }

    /** Takes back the last move made, which has to be this one. */
    void unmake(int move) {
        int to = to(move);
        int piece = moved(move);
        int captured = captured(move);
        int promotion = promotion(move);
        int us = side ^ 1;
        side = us;
        fullmoveNumber -= us;
        if ((move & CASTLING) != 0) {
            remove(us * 6 + ROOK, rookTo(move));
            put(us * 6 + ROOK, rookFrom(move));
        }
        remove(promotion == 0 ? piece : us * 6 + promotion, to);
        put(piece, from(move));
        if (captured != EMPTY) {
            put(captured, capturedAt(move));
        }
        recall();
    }

    /** Lets the side to move pass, which no rule allows but the search learns from. */
    void makeNull() {
        remember();
        side ^= 1;
        key ^= enPassantKey ^ BLACK_KEY;
        enPassantKey = 0;
        enPassant = NO_SQUARE;
        // positions on either side of a pass are not repetitions of each other
        halfmoveClock = 0;
    }

    void unmakeNull() {
        side ^= 1;
        recall();
    }

    private void remember() {
        if (past == pastKeys.length) {
            pastKeys = Arrays.copyOf(pastKeys, past * 2 + 4);
            pastStates = Arrays.copyOf(pastStates, past * 2 + 4);
        }
        pastKeys[past] = key;
        pastStates[past++] = castling | enPassant + 1 << 4 | (enPassantKey != 0 ? 1 << 11 : 0) | halfmoveClock << 12;
    }

    private void recall() {
        key = pastKeys[--past];
        int state = pastStates[past];
        castling = state & 15;
        enPassant = (state >> 4 & 127) - 1;
        enPassantKey = (state & 1 << 11) != 0 ? EN_PASSANT_KEYS[enPassant & 7] : 0;
        halfmoveClock = state >>> 12;
    }

    private void keyEnPassant() {
        enPassantKey = canTakeEnPassant() ? EN_PASSANT_KEYS[enPassant & 7] : 0;
        key ^= enPassantKey;
    }

    /** Whether the side to move has a legal en passant capture. */
    boolean canTakeEnPassant() {
        if (enPassant == NO_SQUARE) {
            return false;
        }
        int them = side ^ 1;
        long taken = 1L << (enPassant ^ 8);
        long takers = Attacks.PAWN[them][enPassant] & pieces[side * 6 + PAWN];
        for (; takers != 0; takers &= takers - 1) {
            // both pawns leave their rank at once, which can uncover a rook neither would alone
            long after = (occupied() ^ Long.lowestOneBit(takers) ^ taken) | 1L << enPassant;
            if ((attackers(kingSquare(side), after) & sides[them] & ~taken) == 0) {
                return true;
            }
        }
        return false;
    }

    /** Whether the side to move is in check. */
    boolean inCheck() {
        return attacked(kingSquare(side), side ^ 1);
    }

    /** Whether the side that just moved left its king to be taken, so that its move was not legal. */
    boolean leftInCheck() {
        return attacked(kingSquare(side ^ 1), side);
    }

    boolean attacked(int square, int by) {
        int first = by * 6;
        if ((Attacks.KNIGHT[square] & pieces[first + KNIGHT]) != 0
                || (Attacks.PAWN[by ^ 1][square] & pieces[first + PAWN]) != 0
                || (Attacks.KING[square] & pieces[first + KING]) != 0) {
            return true;
        }
        long occupied = occupied();
        long queens = pieces[first + QUEEN];
        return (Attacks.bishop(square, occupied) & (pieces[first + BISHOP] | queens)) != 0
                || (Attacks.rook(square, occupied) & (pieces[first + ROOK] | queens)) != 0;
    }

    /** Both sides' pieces that attack a square when only {@code occupied} blocks. */
    private long attackers(int square, long occupied) {
        long queens = pieces[QUEEN] | pieces[6 + QUEEN];
        return Attacks.PAWN[BLACK][square] & pieces[PAWN]
                | Attacks.PAWN[WHITE][square] & pieces[6 + PAWN]
                | Attacks.KNIGHT[square] & (pieces[KNIGHT] | pieces[6 + KNIGHT])
                | Attacks.KING[square] & (pieces[KING] | pieces[6 + KING])
                | Attacks.bishop(square, occupied) & (pieces[BISHOP] | pieces[6 + BISHOP] | queens)
                | Attacks.rook(square, occupied) & (pieces[ROOK] | pieces[6 + ROOK] | queens);
    }

    /**
     * Writes the side to move's moves into {@code out} and returns how many there are. Some may leave its king in
     * check; castling never does.
     *
     * @param noisyOnly only captures and new queens
     */
    int generate(int[] out, boolean noisyOnly) {
        int first = side * 6;
        long own = sides[side];
        long enemy = sides[side ^ 1];
        long occupied = own | enemy;
        long targets = noisyOnly ? enemy : ~own;
        int count = generatePawns(out, noisyOnly);
        for (int type = KNIGHT; type <= KING; type++) {
            int piece = first + type;
            for (long from = pieces[piece]; from != 0; from &= from - 1) {
                int square = Long.numberOfTrailingZeros(from);
                for (long to = Attacks.of(type, square, occupied) & targets; to != 0; to &= to - 1) {
                    int target = Long.numberOfTrailingZeros(to);
                    out[count++] = move(square, target, piece, squares[target]);
                }
            }
        }
        if (!noisyOnly && (castling >> side * 2 & 3) != 0) {
            count = generateCastling(out, count, occupied);
        }
        return count;
    }

    private int generatePawns(int[] out, boolean noisyOnly) {
        int count = 0;
        int piece = side * 6 + PAWN;
        int forward = side == WHITE ? 8 : -8;
        int lastRank = side == WHITE ? 7 : 0;
        int startRank = side == WHITE ? 1 : 6;
        long enemy = sides[side ^ 1];
        for (long from = pieces[piece]; from != 0; from &= from - 1) {
            int square = Long.numberOfTrailingZeros(from);
            int ahead = square + forward;
            boolean promotes = ahead >> 3 == lastRank;
            for (long to = Attacks.PAWN[side][square] & enemy; to != 0; to &= to - 1) {
                int target = Long.numberOfTrailingZeros(to);
                count = addPawnMove(out, count, move(square, target, piece, squares[target]), promotes, false);
            }
            if (enPassant != NO_SQUARE && (Attacks.PAWN[side][square] & 1L << enPassant) != 0) {
                out[count++] = move(square, enPassant, piece, (side ^ 1) * 6 + PAWN) | EN_PASSANT;
            }
            if (squares[ahead] != EMPTY || noisyOnly && !promotes) {
                continue;
            }
            count = addPawnMove(out, count, move(square, ahead, piece, EMPTY), promotes, noisyOnly);
            if (square >> 3 == startRank && squares[ahead + forward] == EMPTY && !noisyOnly) {
                out[count++] = move(square, ahead + forward, piece, EMPTY) | DOUBLE_STEP;
            }
        }
        return count;
    }

    private static int addPawnMove(int[] out, int count, int move, boolean promotes, boolean queenOnly) {
        if (!promotes) {
            out[count++] = move;
            return count;
        }
        for (int type = QUEEN; type >= (queenOnly ? QUEEN : KNIGHT); type--) {
            out[count++] = move | type << 12;
        }
        return count;
    }

    private int generateCastling(int[] out, int count, long occupied) {
        int king = side == WHITE ? 4 : 60;
        int enemy = side ^ 1;
        int rights = castling >> side * 2;
        if (attacked(king, enemy)) {
            return count;
        }
        int piece = side * 6 + KING;
        if ((rights & WHITE_KING_SIDE) != 0
                && (occupied & 0b11L << king + 1) == 0
                && !attacked(king + 1, enemy)
                && !attacked(king + 2, enemy)) {
            out[count++] = move(king, king + 2, piece, EMPTY) | CASTLING;
        }
        // the rook may cross an attacked square, the b-file's, but the king may not
        if ((rights & WHITE_QUEEN_SIDE) != 0
                && (occupied & 0b111L << king - 3) == 0
                && !attacked(king - 1, enemy)
                && !attacked(king - 2, enemy)) {
            out[count++] = move(king, king - 2, piece, EMPTY) | CASTLING;
        }
        return count;
    }

    boolean hasLegalMove() {
        int[] moves = new int[MAX_MOVES];
        int count = generate(moves, false);
        for (int i = 0; i < count; i++) {
            if (legal(moves[i])) {
                return true;
            }
        }
        return false;
    }

    boolean legal(int move) {
        make(move);
        boolean legal = !leftInCheck();
        unmake(move);
        return legal;
    }

    /** Whether no series of moves, however bad, can end in mate: too little is left on both sides. */
    boolean insufficientMaterial() {
        if ((pieces[PAWN] | pieces[6 + PAWN] | pieces[ROOK] | pieces[6 + ROOK] | pieces[QUEEN] | pieces[6 + QUEEN])
                != 0) {
            return false;
        }
        long knights = pieces[KNIGHT] | pieces[6 + KNIGHT];
        long bishops = pieces[BISHOP] | pieces[6 + BISHOP];
        if (Long.bitCount(knights | bishops) <= 1) {
            return true;
        }
        long light = 0x55AA55AA55AA55AAL;
        return knights == 0 && ((bishops & light) == 0 || (bishops & ~light) == 0);
    }

    /** How many moves back this board knows; what {@link #repeated} takes as its root. */
    int past() {
        return past;
    }

    /**
     * Whether the search should call this position a draw by repetition: it stood here twice before, or once since the
     * search began, for a side that can force it back once can do so again.
     */
    boolean repeated(int root) {
        int seen = 0;
        for (int i = past - 4; i >= 0 && i >= past - halfmoveClock; i -= 2) {
            if (pastKeys[i] == key && (i >= root || ++seen == 2)) {
                return true;
            }
        }
        return false;
    }

    /** What a move wins before anyone takes back: the piece taken and what a pawn turns into, in centipawns. */
    static int takes(int move) {
        int captured = captured(move);
        int promotion = promotion(move);
        return (captured == EMPTY ? 0 : EXCHANGE_VALUE[captured % 6])
                + (promotion == 0 ? 0 : EXCHANGE_VALUE[promotion] - EXCHANGE_VALUE[PAWN]);
    }

    /**
     * What a move wins once both sides have taken back on its square for as long as it pays them, in centipawns.
     *
     * @param gains room to work in, one more than the pieces on the board
     */
    int exchange(int move, int[] gains) {
        int to = to(move);
        int attacker = promotion(move) == 0 ? moved(move) % 6 : promotion(move);
        long occupied = occupied();
        gains[0] = takes(move);
        if ((move & EN_PASSANT) != 0) {
            occupied ^= 1L << capturedAt(move);
        }
        long from = 1L << from(move);
        int mover = side;
        int depth = 0;
        while (from != 0) {
            depth++;
            gains[depth] = EXCHANGE_VALUE[attacker] - gains[depth - 1];
            occupied ^= from;
            mover ^= 1;
            long attackers = attackers(to, occupied) & occupied & sides[mover];
            from = 0;
            for (int type = PAWN; type <= KING && from == 0; type++) {
                from = Long.lowestOneBit(attackers & pieces[mover * 6 + type]);
                attacker = type;
            }
        }
        while (--depth > 0) {
            gains[depth - 1] = -Math.max(-gains[depth - 1], gains[depth]);
        }
        return gains[0];
    }
}
