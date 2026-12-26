package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import org.joml.Vector3f;

/**
 * When everything in the performance of a move happens, in seconds from its start. Both sides work it out from the move
 * alone: a client plays it, and the server knows by it when the next move may be made.
 *
 * @param strikes when who moves begins to strike; for a knight's move when it gathers for its leap, else {@link #NEVER}
 * @param breaks when who is taken breaks
 * @param leaves when who moves sets out for its square, from where it struck or from where it stood
 * @param arrives when it is there
 * @param rises when a promoted pawn begins to become what it becomes
 * @param threatens when a check is called
 * @param ends when all is over and the next may move
 * @param stop how far from its first square it strikes
 */
public record Staging(
        float strikes, float breaks, float leaves, float arrives, float rises, float threatens, float ends, float stop) {

    /** The time of what does not happen. */
    public static final float NEVER = -1f;

    /** To turn on the spot. */
    public static final float TURN = 0.28f;
    /** To come up to speed, and to stop. */
    private static final float RAMP = 0.32f;
    /** No way takes longer: who has far to go runs faster. */
    private static final float LONGEST = 2.6f;
    /** When in its leap a knight is in the air. */
    public static final float TAKES_OFF = 0.50f;
    public static final float LANDS = 1.16f;

    /** How long the pieces of a new game take to come out of the board. */
    public static final float ENTRANCE = 3.6f;
    public static final float PROMOTION = 3.2f;
    public static final float CHECK = 1.1f;
    /** The way behind the back rank a rook takes round its king. */
    public static final float BEHIND = 1.35f;

    public static Staging of(Move move) {
        PieceBody body = PieceBody.of(move.piece().type());
        Vector3f from = ChessCourt.middle(move.from());
        Vector3f to = ChessCourt.middle(move.to());
        float strikes = NEVER;
        float breaks = NEVER;
        float leaves = TURN;
        float arrives;
        float stop = 0f;
        if (body.type() == PieceType.KNIGHT) {
            strikes = TURN;
            leaves = strikes + TAKES_OFF;
            arrives = strikes + LANDS;
            breaks = move.isCapture() ? arrives : NEVER;
        } else if (move.isCapture()) {
            Vector3f victim = ChessCourt.middle(move.capturedAt());
            stop = Math.max(0f, from.distance(victim) - body.reach());
            strikes = TURN + travel(body, stop);
            breaks = strikes + body.contact();
            // the clip's end is only its lowering of the arms
            leaves = strikes + body.strike() - 0.2f;
            Vector3f struckFrom = new Vector3f(from).lerp(victim, stop / from.distance(victim));
            arrives = leaves + travel(body, struckFrom.distance(to));
        } else {
            arrives = leaves + travel(body, from.distance(to));
        }
        float done = body.type() == PieceType.KNIGHT ? strikes + body.strike() : arrives;
        if (move.isCastling()) {
            done = Math.max(done, TURN + travel(PieceBody.of(PieceType.ROOK), roundTheKing(move.rookFrom(), move.rookTo())));
        }
        done += TURN;
        float rises = NEVER;
        if (move.isPromotion()) {
            rises = done;
            done += PROMOTION;
        }
        float threatens = NEVER;
        if (move.check()) {
            threatens = done;
            done += CHECK;
        }
        return new Staging(strikes, breaks, leaves, arrives, rises, threatens, done, stop);
    }

    /** How long the way of a rook is that castles: back out of the rank, along it, and in again. */
    public static float roundTheKing(Square from, Square to) {
        return 2 * BEHIND + ChessCourt.middle(from).distance(ChessCourt.middle(to));
    }

    /** How fast {@code body} goes in the middle of a way of {@code distance}. */
    public static float pace(PieceBody body, float distance) {
        float pace = distance < 2.4f * ChessCourt.SQUARE ? body.walkSpeed() * 1.12f : body.runSpeed() * 1.15f;
        return Math.max(pace, distance / (LONGEST - RAMP));
    }

    /** How long it takes for a way of {@code distance}, from standing to standing. */
    public static float travel(PieceBody body, float distance) {
        if (distance < 0.02f) {
            return 0f;
        }
        float pace = pace(body, distance);
        // so short a way that it slows down before it is up to speed
        return distance < pace * RAMP ? 2 * (float) Math.sqrt(distance * RAMP / pace) : distance / pace + RAMP;
    }

    /** How far along a way of {@code distance} it is after {@code time}. */
    public static float gone(PieceBody body, float distance, float time) {
        float whole = travel(body, distance);
        if (time >= whole) {
            return distance;
        }
        if (time <= 0f) {
            return 0f;
        }
        float gathers = pace(body, distance) / RAMP;
        float ramp = Math.min(RAMP, whole / 2);
        if (time < ramp) {
            return gathers * time * time / 2;
        }
        float left = whole - time;
        if (left < ramp) {
            return distance - gathers * left * left / 2;
        }
        return gathers * ramp * ramp / 2 + gathers * ramp * (time - ramp);
    }
}
