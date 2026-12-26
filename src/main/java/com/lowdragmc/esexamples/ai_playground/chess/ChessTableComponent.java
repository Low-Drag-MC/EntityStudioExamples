package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Game;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Level;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Opponent;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Thought;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The game on a board: its moves, who plays, and what each may do. The server decides; every client is sent the whole game
 * as its one line, and stages by itself what was played since it last looked ({@link View}).
 */
public final class ChessTableComponent extends ESComponent {

    public static final String TYPE = ChessExample.NS + ":table";

    /** What shows the game on a client. */
    public interface View {
        /** Each client tick, and each frame: {@code seconds} since the last. */
        void tick();

        void frame(float seconds);

        /** Whether the board now rests elsewhere than where this was made for it. */
        boolean isLeftBehind();

        /** The board is gone from here. */
        void close();
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<ChessTableComponent, View> views;

    /** How far off a player may still play, and how long one may be away before the seat is another's. */
    public static final double REACH = 40;
    private static final int AWAY = 20 * 30;
    /** How long after a game the board is still that of who played, for as long as they are there. */
    public static final int THEIRS = 20 * 60;
    /** How far from the middle a player is brought to stand, before the throne and behind the stair. */
    private static final float STANDS = 11.7f;
    /** What the computer lets pass after a performance, before it moves. */
    private static final float BREATH = 0.35f;
    /** From when on, and up to which advantage of its own in centipawns, the computer agrees to a draw. */
    private static final int DRAWS_FROM = 40;
    private static final int DRAWS_UP_TO = 25;

    private static final ExecutorService THINKERS = Executors.newFixedThreadPool(2, work -> {
        Thread thread = new Thread(work, "chess opponent");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private Game game = new Game();
    private Seat white = Seat.EMPTY;
    private Seat black = Seat.EMPTY;
    /** The computer's {@link Level}, by its number. */
    private int strength = Level.CASUAL.number();
    /** The {@link Side} that offers a draw, by its ordinal, or -1. */
    private int offer = -1;
    /** Counts the games: another one is a new set of pieces, not moves taken back. */
    private int round;
    /** Whether the last game is over for so long that anybody may begin another. */
    private boolean open;

    @Nullable
    private transient View view;
    /** Client: whether the server has said how the game stands. A board that has only just come does not know it yet. */
    private transient boolean told;
    /** The game time from which on a move may be made. */
    private transient long readyAt;
    @Nullable
    private transient Thinking thinking;
    /** How well the computer thought of its own last move. After a load that is not known, and it agrees to no draw. */
    private transient int lastScore = Integer.MAX_VALUE;
    private transient int whiteAway;
    private transient int blackAway;
    /** For how many ticks the game has been over. */
    private transient int over;

    /** The computer at work on the position after {@code moves} of {@code round}. */
    private static final class Thinking {
        final int round;
        final int moves;
        volatile boolean cancelled;
        CompletableFuture<Thought> thought;

        Thinking(int round, int moves) {
            this.round = round;
            this.moves = moves;
        }
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        int kept = ESStateField.NET | ESStateField.SAVE;
        builder.as(ChessTableComponent.class)
                .varInt("round", kept, t -> t.round, (t, v) -> t.round = v)
                .utf("game", kept, t -> t.game.save(), (t, v) -> t.game = loaded(v))
                .utf("white", kept, t -> t.white.save(), (t, v) -> t.white = Seat.load(v))
                .utf("black", kept, t -> t.black.save(), (t, v) -> t.black = Seat.load(v))
                .varInt("strength", kept, t -> t.strength, (t, v) -> t.strength = Math.clamp(v, 1, Level.values().length))
                .varInt("offer", ESStateField.NET, t -> t.offer, (t, v) -> t.offer = v)
                .bool("open", ESStateField.NET, t -> t.open, (t, v) -> t.open = v);
    }

    @Override
    protected void onStateReceived(long frame) {
        told = true;
    }

    private static Game loaded(String save) {
        try {
            return Game.load(save);
        } catch (IllegalArgumentException e) {
            return new Game();
        }
    }

    // ---- what is so, on both sides

    public Game game() {
        return game;
    }

    public int round() {
        return round;
    }

    public Seat seat(Side side) {
        return side == Side.WHITE ? white : black;
    }

    /** How well the computer plays here. */
    public Level strength() {
        return Level.ofNumber(strength);
    }

    /** Whether both sides are taken: moves can be made until the game is over. */
    public boolean isPlaying() {
        return !white.isEmpty() && !black.isEmpty() && !game.isOver();
    }

    /** Whether {@code player} plays {@code side}. */
    public boolean plays(Player player, Side side) {
        return seat(side).has(player);
    }

    /** The side {@code player} plays; of both, the one whose turn it is; null for a watcher. */
    @Nullable
    public Side sideOf(Player player) {
        Side turn = game.sideToMove();
        return plays(player, turn) ? turn : plays(player, turn.other()) ? turn.other() : null;
    }

    /** Whether it is on {@code player} to move. */
    public boolean mayMove(Player player) {
        return isPlaying() && plays(player, game.sideToMove());
    }

    /** Whether the computer is thinking about its move. */
    public boolean isComputersTurn() {
        return isPlaying() && seat(game.sideToMove()).isComputer();
    }

    public boolean againstComputer() {
        return white.isComputer() != black.isComputer();
    }

    /** The side that offers a draw, or null. */
    @Nullable
    public Side drawOffer() {
        return offer < 0 || offer > 1 ? null : Side.values()[offer];
    }

    /** Whether {@code player} may begin another game here: nobody else is in the middle of one, or has just played one. */
    public boolean mayBegin(Player player) {
        boolean others = white.isPlayer() && !white.has(player) || black.isPlayer() && !black.has(player);
        return !others || (sideOf(player) != null ? game.isOver() || game.moves().isEmpty() : game.isOver() && open);
    }

    /** Whether {@code player} may take the empty one of the two seats. */
    public boolean mayJoin(Player player) {
        return white.isEmpty() != black.isEmpty() && sideOf(player) == null && !game.isOver();
    }

    // ---- what players do, on the server

    /** Does what {@code player} asks for, if they may. The numbers' meaning is the action's: see {@link ChessAct}. */
    public void act(ServerPlayer player, ChessAct.Action action, int a, int b, int c) {
        Entity host = hostEntity();
        if (host == null || host.level() != player.level() || host.distanceToSqr(player) > REACH * REACH) {
            return;
        }
        Side side = sideOf(player);
        switch (action) {
            case BEGIN -> begin(player, a, b, c);
            case JOIN -> join(player);
            case LEAVE -> leave(player);
            case MOVE -> {
                if (mayMove(player) && isReady() && a >= 0 && a < 64 && b >= 0 && b < 64) {
                    PieceType promotion = c < 0 || c >= PieceType.values().length ? null : PieceType.values()[c];
                    game.position().move(Square.at(a), Square.at(b), promotion).ifPresent(this::play);
                }
            }
            case TAKE_BACK -> {
                if (side != null && !game.moves().isEmpty() && mayTakeBack()) {
                    takeBack(side);
                }
            }
            case RESIGN -> {
                if (side != null && isPlaying()) {
                    game.resign(side);
                    changed();
                }
            }
            case DRAW -> {
                if (side != null && isPlaying()) {
                    draw(player, side);
                }
            }
            case DECLINE -> {
                if (side != null && offer == side.other().ordinal()) {
                    offer = -1;
                    changed();
                }
            }
            case AGAIN -> {
                if (side != null && game.isOver()) {
                    again(a == 1);
                }
            }
        }
    }

    /** Moves are taken back by who plays alone: from a friend one would have to ask for it. */
    public boolean mayTakeBack() {
        return againstComputer() || playsItself();
    }

    /** Whether one player plays both sides. */
    private boolean playsItself() {
        return white.isPlayer() && white.equals(black);
    }

    private void begin(ServerPlayer player, int with, int as, int number) {
        if (!mayBegin(player) || with < 0 || with >= ChessAct.With.values().length) {
            return;
        }
        Seat self = Seat.of(player);
        Seat other = switch (ChessAct.With.values()[with]) {
            case COMPUTER, NOBODY -> Seat.COMPUTER;
            case FRIEND -> Seat.EMPTY;
            case SELF -> self;
        };
        if (with == ChessAct.With.NOBODY.ordinal()) {
            self = Seat.COMPUTER;
        }
        white = as == Side.BLACK.ordinal() ? other : self;
        black = as == Side.BLACK.ordinal() ? self : other;
        strength = Math.clamp(number, 1, Level.values().length);
        anew();
        bring(player, as == Side.BLACK.ordinal() ? Side.BLACK : Side.WHITE);
    }

    /** Another game for who sits here now; one who has left meanwhile leaves the seat to a friend. */
    private void again(boolean change) {
        if (change) {
            Seat seat = white;
            white = black;
            black = seat;
        }
        anew();
        for (Side side : Side.values()) {
            // who plays both sides may stay where they are
            if (!playsItself() && present(seat(side)) instanceof ServerPlayer player && player.isAlive()) {
                bring(player, side);
            }
        }
    }

    private void anew() {
        game = new Game();
        offer = -1;
        round++;
        changed();
        if (isPlaying()) {
            readyIn(Staging.ENTRANCE);
        }
    }

    /** Goes on from {@code other}, with the same players: a position to practise, or to be tried. */
    public void lay(Game other) {
        game = other;
        offer = -1;
        round++;
        readyIn(0f);
        changed();
    }

    /** Brings {@code player} before their throne, unless they stand on that side of the court already, off the board. */
    private void bring(ServerPlayer player, Side side) {
        PrefabInstance board = owner().root().tree();
        Vec3 origin = board.levelOrigin(1f);
        Quaternionf turned = board.hostToWorld(new Matrix4f(), 1f, origin.x, origin.y, origin.z).getNormalizedRotation(new Quaternionf());
        int towards = side == Side.WHITE ? 1 : -1;
        Vector3f at = new Quaternionf(turned).conjugate().transform(player.position().subtract(origin).toVector3f());
        if (at.z * towards > ChessCourt.RIM && Math.hypot(at.x, at.z) < ChessCourt.RADIUS && Math.abs(at.y) < 2f) {
            return;
        }
        Vector3f seat = turned.transform(new Vector3f(0f, ChessCourt.FLOOR + 0.02f, towards * STANDS));
        Vector3f look = turned.transform(new Vector3f(0f, 0f, -towards));
        player.teleportTo(
                player.serverLevel(), origin.x + seat.x, origin.y + seat.y, origin.z + seat.z,
                (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 22f);
    }

    private void join(ServerPlayer player) {
        if (!mayJoin(player)) {
            return;
        }
        Side free = white.isEmpty() ? Side.WHITE : Side.BLACK;
        if (free == Side.WHITE) {
            white = Seat.of(player);
        } else {
            black = Seat.of(player);
        }
        bring(player, free);
        changed();
        if (game.moves().isEmpty()) {
            readyIn(Staging.ENTRANCE);
        }
    }

    private void leave(ServerPlayer player) {
        boolean alone = !hasOpponent(player);
        if (white.has(player)) {
            white = Seat.EMPTY;
        }
        if (black.has(player)) {
            black = Seat.EMPTY;
        }
        if (alone) {
            white = Seat.EMPTY;
            black = Seat.EMPTY;
        }
        changed();
    }

    /** Whether another player sits across from {@code player}. */
    private boolean hasOpponent(Player player) {
        return white.isPlayer() && !white.has(player) || black.isPlayer() && !black.has(player);
    }

    private void draw(ServerPlayer player, Side side) {
        if (game.claimableDraw().isPresent()) {
            game.claimDraw();
        } else if (white.equals(black)) {
            game.agreeDraw();
        } else if (seat(side.other()).isComputer()) {
            if (game.moves().size() >= DRAWS_FROM && lastScore <= DRAWS_UP_TO) {
                game.agreeDraw();
            } else {
                player.displayClientMessage(Component.translatable("es_examples_chess.computer_plays_on"), true);
            }
        } else if (offer == side.other().ordinal()) {
            game.agreeDraw();
        } else {
            offer = side.ordinal();
        }
        changed();
    }

    private void play(Move move) {
        if (offer == move.side().other().ordinal()) {
            // who moves on has not taken the draw
            offer = -1;
        }
        game.play(move);
        readyIn(Staging.of(move).ends());
        changed();
    }

    /** Takes back until it is {@code side}'s turn again, at least one move; and only that of who plays both sides. */
    private void takeBack(Side side) {
        do {
            game.undo();
        } while (!playsItself() && game.sideToMove() != side && !game.moves().isEmpty());
        offer = -1;
        readyIn(0.8f);
        changed();
    }

    private void readyIn(float seconds) {
        readyAt = level().getGameTime() + Math.round(seconds * 20);
    }

    /** Whether the last move's performance is over. */
    public boolean isReady() {
        // a client may be a moment ahead of the server's count
        return level().getGameTime() >= readyAt - 4;
    }

    private void changed() {
        if (thinking != null) {
            thinking.cancelled = true;
            thinking = null;
        }
        markStateDirty();
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        if (level().isClientSide()) {
            if (view != null && view.isLeftBehind()) {
                view.close();
                view = null;
            }
            // made sooner, it would take the first word of a game in progress for the beginning of one, or for its end
            if (view == null && told && views != null) {
                view = views.apply(this);
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        if (isComputersTurn()) {
            think();
        }
        whiteAway = away(white, whiteAway);
        blackAway = away(black, blackAway);
        if (whiteAway > AWAY) {
            white = black.isPlayer() && !black.equals(white) ? Seat.EMPTY : emptied();
            whiteAway = 0;
            changed();
        }
        if (blackAway > AWAY) {
            black = white.isPlayer() && !white.equals(black) ? Seat.EMPTY : emptied();
            blackAway = 0;
            changed();
        }
        over = game.isOver() ? over + 1 : 0;
        if (open != (over > THEIRS)) {
            open = !open;
            markStateDirty();
        }
    }

    /** Nobody is left to play here. */
    private Seat emptied() {
        white = Seat.EMPTY;
        black = Seat.EMPTY;
        return Seat.EMPTY;
    }

    private int away(Seat seat, int ticks) {
        return !seat.isPlayer() || present(seat) != null ? 0 : ticks + 1;
    }

    /** Who has {@code seat}, if it is a player and they are at the board. */
    @Nullable
    private Player present(Seat seat) {
        Player player = seat.isPlayer() ? level().getPlayerByUUID(seat.player()) : null;
        return player != null && hostEntity().distanceToSqr(player) < REACH * REACH ? player : null;
    }

    private void think() {
        int moves = game.moves().size();
        if (thinking == null || thinking.round != round || thinking.moves != moves) {
            Thinking next = new Thinking(round, moves);
            Game copy = game.copy();
            Opponent opponent = new Opponent(strength(), level().getRandom().nextLong());
            next.thought = CompletableFuture.supplyAsync(() -> opponent.choose(copy, () -> next.cancelled), THINKERS);
            thinking = next;
            return;
        }
        if (thinking.thought.isDone() && level().getGameTime() >= readyAt + Math.round(BREATH * 20)) {
            Thought thought;
            try {
                thought = thinking.thought.join();
            } catch (CompletionException e) {
                // asked again, it thinks anew
                ESExamples.LOGGER.error("the chess opponent stopped thinking of {}", game.save(), e.getCause());
                thinking = null;
                readyIn(5f);
                return;
            }
            lastScore = thought.score();
            // by the squares: the move is another position's object
            Optional<Move> move = game.position().move(thought.move().from(), thought.move().to(), thought.move().promotion());
            move.ifPresent(this::play);
        }
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        if (view != null) {
            view.frame(deltaSeconds);
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (thinking != null) {
            thinking.cancelled = true;
            thinking = null;
        }
        if (view != null) {
            view.close();
            view = null;
        }
    }

    @Nullable
    public View view() {
        return view;
    }
}
