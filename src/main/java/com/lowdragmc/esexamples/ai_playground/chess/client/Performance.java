package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.Staging;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Piece;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Position;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Result;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Puts what happens on the board into timelines: a move, a new game's beginning, and how one ends. */
final class Performance {

    /** The light a victim is lifted by, and how high: as far under it is the floor its pieces fall to. */
    private static final float LIFTED = 1.2f;
    /** Over what comes between, at the middle of its leap. */
    private static final float LEAPS = 2.5f;
    /** How long a shot of a fight lasts after the blow. */
    private static final float LINGERS = 1.15f;

    private final Stage stage;
    private final Effects effects;
    private final TableCamera camera;

    Performance(Stage stage) {
        this.stage = stage;
        effects = stage.effects();
        camera = stage.camera();
    }

    // ---- a move

    Timeline of(Move move) {
        Staging when = Staging.of(move);
        Timeline line = new Timeline();
        Statue mover = stage.at(move.from());
        Vector3f from = ChessCourt.middle(move.from());
        Vector3f to = ChessCourt.middle(move.to());
        Statue victim = move.isCapture() ? stage.at(move.capturedAt()) : null;
        line.at(0f, () -> {
            stage.moves(move);
            mover.rim(0.55f);
        });
        if (mover.body.type() == PieceType.KNIGHT) {
            leap(line, when, mover, victim, from, to);
        } else if (victim != null) {
            Vector3f prey = ChessCourt.middle(move.capturedAt());
            Vector3f stand = new Vector3f(from).lerp(prey, when.stop() / from.distance(prey));
            line.at(0f, () -> mover.face(Place.yaw(from, prey)));
            walk(line, mover, from, stand, Staging.TURN);
            line.at(Math.max(0.05f, when.strikes() - 0.55f), () -> victim.face(Place.yaw(prey, from)));
            line.at(Math.max(0.1f, when.strikes() - 0.2f), () -> victim.play("brace"));
            fight(line, when, mover, victim, stand, prey);
            line.at(when.leaves(), () -> mover.face(Place.yaw(stand, to)));
            walk(line, mover, stand, to, when.leaves());
        } else {
            line.at(0f, () -> mover.face(Place.yaw(from, to)));
            walk(line, mover, from, to, Staging.TURN);
        }
        if (move.isCastling()) {
            roundTheKing(line, stage.at(move.rookFrom()), move);
        }
        float settled = Math.max(when.arrives(), when.ends() - Staging.TURN);
        if (when.threatens() >= 0) {
            settled = when.threatens() - Staging.TURN;
        }
        if (when.rises() >= 0) {
            settled = when.rises() - Staging.TURN;
            promotion(line, when.rises(), mover, move);
        }
        line.at(Math.max(when.arrives(), Math.min(settled, when.arrives() + 0.4f)), () -> {
            mover.faceHome();
            mover.rim(0f);
        });
        if (when.threatens() >= 0) {
            check(line, when.threatens(), move);
        }
        return line.until(when.ends());
    }

    private void walk(Timeline line, Statue who, Vector3f from, Vector3f to, float start) {
        float far = from.distance(to);
        if (far < 0.02f) {
            return;
        }
        line.during(start, start + Staging.travel(who.body, far),
                time -> who.at.set(from).lerp(to, Staging.gone(who.body, far, time) / far));
    }

    /** Behind its own back rank, so that it meets nobody. */
    private void roundTheKing(Timeline line, Statue rook, Move move) {
        Vector3f from = ChessCourt.middle(move.rookFrom());
        Vector3f to = ChessCourt.middle(move.rookTo());
        float behind = (move.side() == Side.WHITE ? 1 : -1) * Staging.BEHIND;
        float whole = Staging.roundTheKing(move.rookFrom(), move.rookTo());
        float along = whole - 2 * Staging.BEHIND;
        line.during(Staging.TURN, Staging.TURN + Staging.travel(rook.body, whole), time -> {
            float gone = Staging.gone(rook.body, whole, time);
            Vector3f before = new Vector3f(rook.at);
            float out = Math.min(1f, Math.min(gone, whole - gone) / Staging.BEHIND);
            float side = Math.clamp((gone - Staging.BEHIND) / along, 0f, 1f);
            rook.at.set(Mth.lerp(side, from.x, to.x), from.y, from.z + behind * out);
            if (before.distance(rook.at) > 1e-4f) {
                rook.face(Place.yaw(before, rook.at));
            }
        });
        line.at(Staging.TURN + Staging.travel(rook.body, whole), rook::faceHome);
    }

    private void leap(Timeline line, Staging when, Statue knight, Statue victim, Vector3f from, Vector3f to) {
        float away = Place.yaw(from, to);
        float start = when.strikes();
        line.at(0f, () -> knight.face(away));
        line.at(start, () -> {
            knight.play(PieceBody.LEAP);
            effects.sound("armour", knight.world(), 0.7f);
        });
        line.at(when.leaves(), () -> {
            knight.carried = true;
            effects.sound("swing", knight.world(), 0.9f, 0.8f);
            effects.play("heavy_step", knight.world());
        });
        line.during(when.leaves(), when.arrives(), time -> {
            float part = time / (when.arrives() - when.leaves());
            knight.at.set(from).lerp(to, part);
            knight.at.y += LEAPS * 4 * part * (1 - part);
        });
        for (int i = 1; i <= 4; i++) {
            line.at(when.leaves() + i * 0.12f, () -> effects.play("trail", knight.side, knight.world(0.9f)));
        }
        if (victim != null) {
            float yaw = Place.yaw(to, from);
            line.at(0.05f, () -> victim.face(yaw));
            line.at(start + 0.25f, () -> victim.play("brace"));
            shot(line, start - 0.1f, when.breaks() + LINGERS, from, to, 7.5f);
            line.during(when.breaks() - 0.12f, when.breaks(), time -> victim.cracks(time / 0.12f));
            line.at(when.breaks(), () -> shatter(victim, knight.body.breaks(), 1f));
        }
        line.at(when.arrives(), () -> {
            knight.carried = false;
            effects.play("quake", knight.world(), victim == null ? 0.6f : 1f);
            effects.sound(victim == null ? "step_heavy" : "quake", knight.world(), 1f);
            effects.shake(knight.world(), victim == null ? 0.35f : 0.8f);
        });
    }

    /** Each kind's own way to take another, from the moment it begins to strike. */
    private void fight(Timeline line, Staging when, Statue mover, Statue victim, Vector3f stand, Vector3f prey) {
        float t = when.strikes();
        shot(line, Math.max(0f, t - 0.5f), when.breaks() + LINGERS, stand, prey, mover.body.type() == PieceType.BISHOP ? 7.6f : 6.4f);
        line.at(t, () -> mover.play(PieceBody.STRIKE));
        Vector3f between = new Vector3f(stand).lerp(prey, 0.75f);
        switch (mover.body.type()) {
            case PAWN -> {
                line.at(t + 0.45f, () -> effects.sound("swing", mover.world(1.2f), 0.7f));
                line.at(t + 0.62f, () -> {
                    effects.sound("bash", victim.world(1f), 1f);
                    effects.play("hit", mover.side, stage.place().world(between.x, between.y + 1.2f, between.z));
                    effects.shake(victim.world(), 0.35f);
                    victim.cracks(0.35f);
                });
                line.at(t + 0.88f, () -> effects.sound("swing", mover.world(1.2f), 0.9f, 1.2f));
            }
            case ROOK -> {
                line.at(t + 0.1f, () -> effects.sound("armour", mover.world(), 1f, 0.7f));
                line.at(t + 0.80f, () -> effects.sound("swing", mover.world(2f), 1f, 0.7f));
                line.at(when.breaks(), () -> {
                    effects.sound("quake", victim.world(), 1f);
                    effects.play("quake", victim.world(), 1.2f);
                });
            }
            case BISHOP -> {
                line.at(t + 0.05f, () -> {
                    effects.sound("charge", mover.world(2f), 0.9f, 1f);
                    effects.play("charge", mover.side, mover.world(2.75f));
                });
                line.at(t + 0.90f, () -> {
                    effects.sound("levitate", victim.world(), 1f, 1f);
                    effects.play("lift", mover.side, victim.world(0.03f));
                    victim.carried = true;
                    victim.rim(1f);
                });
                line.during(t + 0.95f, when.breaks(), time -> {
                    float part = time / (when.breaks() - t - 0.95f);
                    victim.at.y = prey.y + LIFTED * Timeline.smooth(part * 1.15f);
                    victim.tilt.set(0.10f * (float) Math.sin(time * 9), 0f, 0.13f * (float) Math.sin(time * 7 + 1)).mul(part);
                    victim.cracks(part * part);
                });
                line.at(when.breaks(), () -> {
                    effects.sound("light_burst", victim.world(1f), 1f, 1f);
                    effects.play("burst", mover.side, victim.world(1.1f));
                });
            }
            case QUEEN -> {
                line.at(t + 0.15f, () -> effects.sound("draw", mover.world(1f), 0.9f));
                line.at(t + 0.50f, () -> effects.sound("swing", mover.world(1.2f), 1f, 1.2f));
                line.at(t + 0.57f, () -> {
                    effects.sound("slash", victim.world(1.2f), 1f);
                    effects.play("slash", mover.side, victim.world(1.25f));
                    effects.shake(victim.world(), 0.25f);
                });
                // cut through already, and does not know it yet
                line.during(t + 0.60f, when.breaks(), time -> victim.cracks(0.25f + 0.5f * time / (when.breaks() - t - 0.60f)));
                line.at(when.breaks() - 0.02f, () -> effects.sound("draw", mover.world(1f), 0.8f, 1.3f));
            }
            case KING -> {
                line.at(t + 0.10f, () -> effects.sound("draw", mover.world(1f), 1f, 0.8f));
                line.at(t + 0.95f, () -> effects.sound("swing", mover.world(2f), 1f, 0.75f));
                line.at(when.breaks() - 0.03f, () -> effects.play("slash", mover.side, victim.world(1.3f)));
                line.at(when.breaks(), () -> {
                    effects.sound("slash", victim.world(1f), 1f, 0.85f);
                    effects.play("quake", victim.world(), 0.9f);
                });
            }
            default -> throw new IllegalStateException(mover.body.type() + " strikes in its own way");
        }
        if (mover.body.type() != PieceType.BISHOP && mover.body.type() != PieceType.QUEEN) {
            line.during(when.breaks() - 0.08f, when.breaks(), time -> victim.cracks(0.35f + 0.65f * time / 0.08f));
        }
        float strength = switch (mover.body.type()) {
            case ROOK, KING -> 1f;
            case BISHOP -> 0.7f;
            default -> 0.5f;
        };
        line.at(when.breaks(), () -> shatter(victim, mover.body.breaks(), strength));
    }

    private void shatter(Statue victim, String way, float strength) {
        Vec3 middle = victim.world(1.1f);
        effects.sound("shatter", middle, 1f);
        effects.play("break", victim.side, middle);
        effects.shake(middle, strength);
        stage.breaks(victim, way);
    }

    private void shot(Timeline line, float from, float to, Vector3f striker, Vector3f prey, float far) {
        line.at(Math.max(0f, from), () -> camera.watch(striker, prey, far, stage.standing(striker, prey)));
        line.at(to, camera::release);
    }

    // ---- what a move may bring with it

    private void promotion(Timeline line, float t, Statue pawn, Move move) {
        Vector3f to = ChessCourt.middle(move.to());
        Statue[] risen = new Statue[1];
        line.at(t, () -> {
            camera.look(to, pawn.home(), 6.6f, 3.1f, stage.standing(to, to));
            pawn.play("kneel", 1.4f);
            effects.play("ascend", pawn.side, stage.place().world(to.x, to.y + 0.02f, to.z));
            effects.sound("promote", pawn.world(), 1f, 1f);
        });
        line.during(t + 0.7f, t + 1.5f, time -> {
            pawn.rim(1f + time);
            pawn.risen(1f - time / 0.8f);
        });
        line.at(t + 1.6f, () -> {
            Statue made = stage.replace(move.to(), pawn, move.arrives());
            made.risen(0f);
            made.rim(1.2f);
            made.play("rise");
            effects.sound("rise", made.world(), 1f, 0.9f);
            risen[0] = made;
        });
        line.during(t + 1.65f, t + 2.6f, time -> risen[0].risen(time / 0.95f));
        line.at(t + 2.7f, () -> risen[0].rim(0f));
        line.at(t + Staging.PROMOTION - 0.15f, camera::release);
    }

    private void check(Timeline line, float t, Move move) {
        Square square = stage.kingSquare(move.side().other());
        line.at(t, () -> {
            Statue king = stage.at(square);
            Statue threat = stage.at(move.to());
            effects.play("check", king.world(0.03f));
            effects.sound("bell_check", king.world(), 1f, 1f);
            threat.face(Place.yaw(threat.at, king.at));
            threat.play("heed");
            king.face(Place.yaw(king.at, threat.at));
            king.play("brace");
        });
        line.at(t + Staging.CHECK - 0.25f, () -> {
            stage.at(move.to()).rest();
            stage.at(move.to()).faceHome();
            if (!move.mate()) {
                stage.at(square).rest();
            }
            stage.at(square).faceHome();
        });
    }

    // ---- the beginning and the end

    /** Both sides come out of the board: from the middle files outwards, the pawns after those behind them. */
    Timeline entrance(Position start) {
        Timeline line = new Timeline();
        List<Statue> old = stage.all();
        line.at(0f, () -> effects.sound("quake", stage.place().world(0f, 0.5f, 0f), 0.7f, 0.8f));
        line.during(0f, 0.45f, time -> old.forEach(statue -> statue.risen(1f - time / 0.45f)));
        line.at(0.46f, stage::clear);
        for (Square square : Square.values()) {
            Piece piece = start.pieceAt(square);
            if (piece == null) {
                continue;
            }
            boolean pawn = piece.type() == PieceType.PAWN;
            float off = Math.abs(square.file() - 3.5f) - 0.5f;
            float t = 0.55f + 0.14f * off + (pawn ? 0.55f : 0f) + (piece.side() == Side.BLACK ? 0.10f : 0f);
            Statue[] made = new Statue[1];
            line.at(t, () -> {
                made[0] = stage.put(square, piece);
                made[0].risen(0f);
                made[0].play("rise", 1.15f);
                effects.play("rise", piece.side(), made[0].world(0.02f));
                if (square.file() % 2 == 0) {
                    effects.sound("rise", made[0].world(), 0.55f);
                }
            });
            line.during(t + 0.02f, t + 1.0f, time -> made[0].risen(time / 0.98f));
        }
        line.at(2.55f, () -> {
            effects.announce("horn_start", 0.8f);
            for (Side side : Side.values()) {
                stage.at(stage.kingSquare(side)).play("cheer");
            }
        });
        return line.until(Staging.ENTRANCE);
    }

    Timeline finale(Result result) {
        Timeline line = new Timeline();
        if (result.outcome() == Result.Outcome.DRAW) {
            line.at(0.2f, () -> {
                effects.announce("horn_draw", 0.8f);
                for (Side side : Side.values()) {
                    stage.at(stage.kingSquare(side)).play("heed");
                }
            });
            line.at(2.2f, () -> {
                for (Side side : Side.values()) {
                    stage.at(stage.kingSquare(side)).rest();
                }
            });
            return line.until(2.4f);
        }
        Side winner = result.outcome() == Result.Outcome.WHITE_WINS ? Side.WHITE : Side.BLACK;
        Statue king = stage.at(stage.kingSquare(winner.other()));
        Vector3f fallen = new Vector3f(king.at);
        line.at(0.05f, () -> {
            camera.look(fallen, king.home(), 6.0f, 4.6f, stage.standing(fallen, fallen));
            king.rim(0f);
        });
        line.at(0.35f, () -> king.play("kneel"));
        line.during(0.6f, 2.2f, time -> king.glow(1f - 0.92f * time / 1.6f));
        line.at(1.55f, () -> {
            effects.sound("king_falls", king.world(), 1f, 1f);
            effects.play("quake", king.world(), 0.8f);
            effects.shake(king.world(), 0.6f);
        });
        List<Statue> winners = new ArrayList<>();
        stage.all().stream().filter(statue -> statue.side == winner).forEach(winners::add);
        line.at(2.5f, () -> {
            effects.announce("horn_win", 0.9f);
            effects.play("victory", winner, stage.place().world(0f, ChessCourt.TOP, 0f));
        });
        for (int i = 0; i < winners.size(); i++) {
            Statue one = winners.get(i);
            float t = 2.5f + 0.09f * (i * 5 % 7);
            line.at(t, () -> {
                one.play("cheer");
                one.rim(0.9f);
                effects.play("won", winner, one.world(0.02f));
            });
            line.at(t + 2.3f, () -> one.play("cheer"));
            line.at(t + 4.4f, () -> one.rim(0f));
        }
        line.at(4.4f, () -> camera.sweep(winner, 4.4f));
        line.at(8.6f, camera::release);
        return line.until(8.8f);
    }
}
