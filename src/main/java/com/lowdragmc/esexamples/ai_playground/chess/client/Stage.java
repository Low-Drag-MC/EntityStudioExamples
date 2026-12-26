package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.MarkLook.Kind;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Game;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Piece;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Position;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * A board as this client shows it: the pieces on it, and the performance of what was played since it last looked at the
 * game. Behind by more than a move or two, as after coming near, it sets the board up as it stands.
 */
public final class Stage implements ChessTableComponent.View {

    /** The boards that are shown here now. */
    static final List<Stage> ALL = new ArrayList<>();

    /** So many moves behind it is not worth performing them. */
    private static final int BEHIND = 2;
    /** How small the taken ones stand at the captor's side, and how far apart. */
    private static final float SMALL = 0.30f;
    private static final float APART = 0.60f;

    private final ChessTableComponent table;
    private final Level level;
    private final PrefabInstance board;
    private final Place place;
    /** Where the board was a tick ago. */
    private Place rested;
    private boolean leftBehind;
    private final TableCamera camera;
    private final Effects effects;
    private final Marks marks;
    private final Hand hand;
    private final Performance performance;
    private final Map<Square, Statue> pieces = new HashMap<>();
    /** In the order they were taken. */
    private final List<Statue> taken = new ArrayList<>();
    /** What goes on beside the performance: pieces lying where they broke. */
    private final List<Remains> beside = new ArrayList<>();
    /** Taken from their squares by the move that is performed, but still standing. */
    private final Map<Square, Statue> doomed = new HashMap<>();
    private final Ambience ambience;

    /** The moves that have been shown. */
    private List<Move> shown;
    private int round;
    private boolean playing;
    private boolean ended;
    private boolean moving;
    @Nullable
    private Timeline now;
    /** Done when {@link #now} is over: the shown game catches up with it. */
    @Nullable
    private Runnable then;

    Stage(ChessTableComponent table) {
        this.table = table;
        board = table.owner().root().tree();
        level = table.level();
        place = Place.of(board);
        rested = place;
        camera = new TableCamera(level, place);
        effects = new Effects(board, level, camera);
        marks = new Marks(level, place);
        hand = new Hand(this);
        performance = new Performance(this);
        ambience = new Ambience(place.origin());
        setUp(table.game());
        round = table.round();
        playing = table.isPlaying();
        ended = table.game().isOver();
        ALL.add(this);
    }

    /** The boards shown here now. */
    public static List<Stage> shown() {
        return List.copyOf(ALL);
    }

    public ChessTableComponent table() {
        return table;
    }

    Place place() {
        return place;
    }

    TableCamera camera() {
        return camera;
    }

    Effects effects() {
        return effects;
    }

    Hand hand() {
        return hand;
    }

    /** Whether something is being performed, or is about to be. */
    public boolean isBusy() {
        return now != null || !shown.equals(table.game().moves()) || table.game().isOver() != ended;
    }

    /** How many of the game's moves have been shown, or begun to be. */
    int told() {
        return Math.min(table.game().moves().size(), shown.size() + (moving ? 1 : 0));
    }

    /** The moves that have been shown. */
    List<Move> shownMoves() {
        return shown;
    }

    /** Whether a move is being performed, and is one of the game's still: not taken back, nor of the game before. */
    boolean isMoving() {
        return moving && table.game().moves().size() > shown.size();
    }

    /** Whether every piece of the game stands on its square, and no other. */
    public boolean showsTheGame() {
        Map<Square, Piece> game = table.game().position().pieces();
        return pieces.size() == game.size() && game.entrySet().stream().allMatch(entry -> {
            Statue statue = pieces.get(entry.getKey());
            return statue != null
                    && statue.body.type() == entry.getValue().type()
                    && statue.side == entry.getValue().side()
                    && statue.at.distance(ChessCourt.middle(entry.getKey())) < 0.01f;
        });
    }

    /** Whether the end of the game has been shown. */
    boolean hasEnded() {
        return ended && now == null;
    }

    // ---- the pieces, for those who move them

    @Nullable
    Statue at(Square square) {
        return pieces.get(square);
    }

    List<Statue> all() {
        return new ArrayList<>(pieces.values());
    }

    /** Where they stand who are neither of the two. */
    List<Vector3f> standing(Vector3f one, Vector3f other) {
        return pieces.values().stream()
                .map(statue -> statue.at)
                .filter(at -> at.distance(one) > 0.9f && at.distance(other) > 0.9f)
                .map(Vector3f::new)
                .toList();
    }

    Square kingSquare(Side side) {
        for (Map.Entry<Square, Statue> entry : pieces.entrySet()) {
            if (entry.getValue().side == side && entry.getValue().body.type() == PieceType.KING) {
                return entry.getKey();
            }
        }
        throw new IllegalStateException(side + " has no king");
    }

    Statue put(Square square, Piece piece) {
        Statue statue = new Statue(level, place, effects, piece, ChessCourt.middle(square));
        Statue before = pieces.put(square, statue);
        if (before != null) {
            before.remove();
        }
        return statue;
    }

    Statue replace(Square square, Statue old, Piece by) {
        old.remove();
        pieces.remove(square, old);
        return put(square, by);
    }

    /** The move's performance begins: from now on who moves counts as where it goes to. */
    void moves(Move move) {
        if (move.isCapture()) {
            Statue victim = pieces.remove(move.capturedAt());
            doomed.put(move.capturedAt(), victim);
        }
        pieces.put(move.to(), pieces.remove(move.from()));
        if (move.isCastling()) {
            pieces.put(move.rookTo(), pieces.remove(move.rookFrom()));
        }
    }

    /** {@code victim} is in pieces from now on. */
    void breaks(Statue victim, String way) {
        doomed.values().remove(victim);
        beside.add(new Remains(level, place, effects, victim, way));
    }

    void clear() {
        pieces.values().forEach(Statue::remove);
        pieces.clear();
        doomed.values().forEach(Statue::remove);
        doomed.clear();
    }

    // ---- following the game

    /** The board as {@code game} stands, with nothing performed. */
    private void setUp(Game game) {
        clear();
        now = null;
        then = null;
        moving = false;
        camera.release();
        game.position().pieces().forEach(this::put);
        shown = List.copyOf(game.moves());
        layTaken();
    }

    /** The taken ones, small, on the stair at the right hand of who took them. */
    private void layTaken() {
        List<Piece> wanted = new ArrayList<>();
        for (Move move : shown) {
            if (move.isCapture()) {
                wanted.add(move.captured());
            }
        }
        boolean same = taken.size() <= wanted.size();
        for (int i = 0; same && i < taken.size(); i++) {
            same = taken.get(i).body.type() == wanted.get(i).type() && taken.get(i).side == wanted.get(i).side();
        }
        if (!same) {
            taken.forEach(Statue::remove);
            taken.clear();
        }
        for (int i = taken.size(); i < wanted.size(); i++) {
            Piece piece = wanted.get(i);
            int before = 0;
            for (int j = 0; j < i; j++) {
                before += wanted.get(j).side() == piece.side() ? 1 : 0;
            }
            int s = piece.side() == Side.BLACK ? 1 : -1;
            float x = s * (ChessCourt.RIM + ChessCourt.STAIR) / 2;
            Statue small = new Statue(
                    level, place, effects, piece, new Vector3f(x, ChessCourt.STEP, s * (9.6f - APART * before)));
            small.scale(SMALL);
            // looking at the board it is no longer on
            small.turnTo(s > 0 ? (float) Math.PI / 2 : (float) -Math.PI / 2);
            taken.add(small);
        }
    }

    private void perform(Timeline line, Runnable then) {
        now = line;
        this.then = then;
    }

    private void follow() {
        Game game = table.game();
        boolean begins = table.isPlaying() && game.moves().isEmpty();
        if (table.round() != round) {
            round = table.round();
            playing = table.isPlaying();
            ended = false;
            camera.release();
            if (begins) {
                enter();
            } else {
                setUp(game);
            }
            return;
        }
        if (begins && !playing) {
            playing = true;
            enter();
            return;
        }
        playing = table.isPlaying();
        if (now != null) {
            return;
        }
        List<Move> moves = game.moves();
        int done = shown.size();
        if (moves.size() > done && moves.subList(0, done).equals(shown)) {
            if (moves.size() - done > BEHIND) {
                setUp(game);
            } else {
                Move next = moves.get(done);
                moving = true;
                perform(performance.of(next), () -> {
                    moving = false;
                    shown = List.copyOf(moves.subList(0, done + 1));
                    layTaken();
                });
            }
        } else if (!moves.equals(shown)) {
            takeBack(game);
        } else if (game.isOver() && !ended) {
            ended = true;
            perform(performance.finale(game.result()), () -> {});
        }
    }

    private void enter() {
        shown = List.of();
        moving = false;
        doomed.values().forEach(Statue::remove);
        doomed.clear();
        taken.forEach(Statue::remove);
        taken.clear();
        perform(performance.entrance(table.game().start()), () -> {});
    }

    /** Who is not where they should be goes into the ground, and comes out of it where they were. */
    private void takeBack(Game game) {
        Map<Square, Piece> wanted = game.position().pieces();
        List<Statue> leave = new ArrayList<>();
        for (Square square : Square.values()) {
            Statue statue = pieces.get(square);
            Piece piece = wanted.get(square);
            if (statue != null && (piece == null || piece.type() != statue.body.type() || piece.side() != statue.side)) {
                leave.add(statue);
                pieces.remove(square);
            }
        }
        List<Move> moves = List.copyOf(game.moves());
        ended = false;
        Timeline line = new Timeline();
        line.during(0f, 0.35f, time -> leave.forEach(statue -> statue.risen(1f - time / 0.35f)));
        line.at(0.36f, () -> leave.forEach(Statue::remove));
        List<Statue> come = new ArrayList<>();
        line.at(0.2f, () -> wanted.forEach((square, piece) -> {
            if (pieces.get(square) == null) {
                Statue statue = put(square, piece);
                statue.risen(0f);
                effects.play("rise", piece.side(), statue.world(0.02f));
                effects.sound("rise", statue.world(), 0.5f, 1.2f);
                come.add(statue);
            }
        }));
        line.during(0.22f, 0.75f, time -> come.forEach(statue -> statue.risen(time / 0.53f)));
        // those going are drawn until they are gone
        leave.forEach(statue -> doomed.put(ChessCourt.squareAt(statue.at.x, statue.at.z), statue));
        line.at(0.37f, doomed::clear);
        perform(line, () -> {
            shown = moves;
            layTaken();
        });
    }

    // ---- every tick and frame

    @Override
    public boolean isLeftBehind() {
        return leftBehind;
    }

    @Override
    public void tick() {
        ambience.tick();
        Place now = Place.of(board);
        // while it is on its way there is no place to put the pieces up anew
        leftBehind = !now.isLike(place) && now.isLike(rested);
        rested = now;
        follow();
        hand.tick();
        Set<Marks.Mark> wanted = new HashSet<>();
        if (!shown.isEmpty()) {
            Move last = shown.getLast();
            wanted.add(new Marks.Mark(Kind.LAST, last.from()));
            wanted.add(new Marks.Mark(Kind.LAST, last.to()));
        }
        Position position = table.game().position();
        if (!isBusy() && position.inCheck()) {
            wanted.add(new Marks.Mark(Kind.CHECK, position.kingSquare(position.sideToMove())));
        }
        hand.marks(wanted);
        marks.want(wanted);
    }

    @Override
    public void frame(float seconds) {
        if (now != null && !now.advance(seconds)) {
            now = null;
            then.run();
            then = null;
        }
        beside.removeIf(remains -> !remains.frame(seconds));
        pieces.values().forEach(statue -> statue.frame(seconds));
        doomed.values().forEach(statue -> statue.frame(seconds));
        taken.forEach(statue -> statue.frame(seconds));
        marks.frame(seconds);
        camera.frame(seconds);
    }

    @Override
    public void close() {
        ALL.remove(this);
        beside.forEach(Remains::remove);
        beside.clear();
        clear();
        taken.forEach(Statue::remove);
        taken.clear();
        marks.clear();
        camera.drop();
        ambience.end();
    }
}
