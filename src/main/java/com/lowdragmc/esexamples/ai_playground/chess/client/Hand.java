package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.MarkLook.Kind;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Piece;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What this client's player points at, has picked and asks the server for. */
final class Hand {

    /** A piece is pointed at by this much round its middle. */
    private static final float WIDE = 0.62f;
    /** So many ticks one waits for the answer to a move: the server says nothing to one that comes too early for it. */
    private static final int WAITS = 30;

    private final Stage stage;
    private final ChessTableComponent table;
    @Nullable
    private Square under;
    @Nullable
    private Square picked;
    /** Where a pawn is to go that has still to be told what it becomes. */
    @Nullable
    private Square promotes;
    /** Asked for and not yet answered: nothing else is asked meanwhile. */
    private int asked = -1;
    private int waits;

    Hand(Stage stage) {
        this.stage = stage;
        table = stage.table();
    }

    // ---- pointing

    /** The square of the piece the ray meets first, or else the one it falls on; null beside the board. */
    @Nullable
    Square pointed(Vec3 from, Vec3 to) {
        Vector3f a = stage.place().local(from);
        Vector3f way = stage.place().local(to).sub(a);
        Square nearest = null;
        float least = Float.MAX_VALUE;
        for (Square square : Square.values()) {
            Statue statue = stage.at(square);
            if (statue != null) {
                float t = meets(a, way, statue.at, WIDE, statue.body.height());
                if (t >= 0 && t < least) {
                    least = t;
                    nearest = square;
                }
            }
        }
        if (nearest != null) {
            return nearest;
        }
        float t = (ChessCourt.TOP - a.y) / way.y;
        return t < 0 || t > 1 ? null : ChessCourt.squareAt(a.x + way.x * t, a.z + way.z * t);
    }

    /** How far along the ray it runs into an upright cylinder, or -1. */
    private static float meets(Vector3f from, Vector3f way, Vector3f foot, float wide, float high) {
        float x = from.x - foot.x;
        float z = from.z - foot.z;
        float a = way.x * way.x + way.z * way.z;
        float b = x * way.x + z * way.z;
        float c = x * x + z * z - wide * wide;
        float inside = b * b - a * c;
        if (a > 1e-6f && inside >= 0) {
            float t = (-b - (float) Math.sqrt(inside)) / a;
            float y = from.y + way.y * t - foot.y;
            if (t >= 0 && t <= 1 && y >= 0 && y <= high) {
                return t;
            }
        }
        // from above, onto its head
        float t = (foot.y + high - from.y) / way.y;
        float dx = x + way.x * t;
        float dz = z + way.z * t;
        return t >= 0 && t <= 1 && dx * dx + dz * dz <= wide * wide ? t : -1f;
    }

    void point(@Nullable Square square) {
        if (square != null && !square.equals(under) && mayMove() && (mine(square) || goes(square))) {
            stage.effects().announce("hover", 0.25f);
        }
        under = square;
    }

    // ---- picking and asking

    private static Player self() {
        return Minecraft.getInstance().player;
    }

    /** Whether it is on this player to move, and the pieces are done moving. */
    boolean mayMove() {
        return table.mayMove(self()) && !stage.isBusy() && asked != table.game().moves().size();
    }

    private boolean mine(Square square) {
        Piece piece = table.game().position().pieceAt(square);
        return piece != null && piece.side() == table.game().sideToMove();
    }

    private boolean goes(Square square) {
        return picked != null && table.game().position().destinations(picked).contains(square);
    }

    /** True when it meant something. */
    boolean click(@Nullable Square square) {
        promotes = null;
        if (!mayMove()) {
            return false;
        }
        if (square == null) {
            boolean had = picked != null;
            pick(null);
            return had;
        }
        if (goes(square)) {
            boolean becomes = table.game().position().legalMovesFrom(picked).stream()
                    .anyMatch(move -> move.to().equals(square) && move.isPromotion());
            if (becomes) {
                promotes = square;
            } else {
                move(square, null);
            }
            return true;
        }
        if (mine(square) && !square.equals(picked)) {
            pick(square);
            return true;
        }
        boolean had = picked != null;
        if (had && !square.equals(picked)) {
            stage.effects().announce("refuse", 0.5f);
        }
        pick(null);
        return had;
    }

    /** Whether a pawn waits to be told what it becomes. */
    boolean promotes() {
        return promotes != null && mayMove();
    }

    void promote(PieceType to) {
        if (promotes()) {
            move(promotes, to);
        }
    }

    private void move(Square to, @Nullable PieceType promotion) {
        ask(ChessAct.Action.MOVE, picked.index(), to.index(), promotion == null ? -1 : promotion.ordinal());
        asked = table.game().moves().size();
        waits = WAITS;
        stage.effects().announce("place", 0.7f);
        Statue statue = stage.at(picked);
        if (statue != null) {
            statue.rest();
            statue.rim(0f);
        }
        picked = null;
        promotes = null;
    }

    void pick(@Nullable Square square) {
        if (square != null && square.equals(picked)) {
            return;
        }
        Statue old = picked == null ? null : stage.at(picked);
        if (old != null) {
            old.rest();
            old.rim(0f);
        }
        picked = square;
        promotes = null;
        Statue now = square == null ? null : stage.at(square);
        if (now != null) {
            now.play("heed");
            now.rim(0.8f);
            stage.effects().announce("pick", 0.6f);
        }
    }

    void ask(ChessAct.Action action, int a, int b, int c) {
        PacketDistributor.sendToServer(new ChessAct(table.hostEntity().getId(), action, a, b, c));
    }

    // ---- every tick

    void tick() {
        if (asked >= 0 && (asked != table.game().moves().size() || --waits <= 0)) {
            asked = -1;
        }
        if (picked != null && !mayMove()) {
            pick(null);
        }
    }

    /** The lights for what is pointed at and picked. */
    void marks(Set<Marks.Mark> into) {
        if (!mayMove()) {
            return;
        }
        if (under != null && (mine(under) || goes(under))) {
            into.add(new Marks.Mark(Kind.HOVER, under));
        }
        if (picked != null) {
            into.add(new Marks.Mark(Kind.PICKED, picked));
            List<Move> moves = table.game().position().legalMovesFrom(picked);
            for (Move move : moves) {
                into.add(new Marks.Mark(move.isCapture() ? Kind.STRIKE : Kind.GO, move.to()));
            }
        }
    }

    /** What stands under the pointer, for the interface to name. */
    @Nullable
    PieceBody named() {
        Piece piece = under == null ? null : table.game().position().pieceAt(under);
        return piece == null ? null : PieceBody.of(piece.type());
    }
}
