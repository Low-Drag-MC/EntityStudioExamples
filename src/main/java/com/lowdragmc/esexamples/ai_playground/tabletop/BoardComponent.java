package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The game on a board: who sits at it, and on the server the battle itself. Who plays, how and at which level are the
 * component's state, for everybody who comes near; the battle is told by {@link BoardNews} to those whose game shows it. It
 * lasts as long as the board is loaded: nothing of it is saved.
 */
public final class BoardComponent extends ESComponent {

    public static final String TYPE = TabletopExample.NS + ":board";

    /** What shows the battle on a client. */
    public interface View {
        void tick();

        /** Each frame: {@code seconds} since the last. */
        void frame(float seconds);

        void hear(BoardNews news);

        /** An order of this player was not taken. */
        void refused(Refusal refusal);

        /** The board is gone from here. */
        void close();
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<BoardComponent, View> views;

    /** How far off a player may still play, and from how far one is told what happens. */
    public static final double REACH = 40;
    private static final double SEES = 64;
    /** How long a player may be gone before the computer takes over their side. */
    private static final int AWAY = 20 * 30;
    /** What one player may ask for in a tick: more than any hand is quick enough for. */
    private static final int ASKS = 20;

    private int round;
    private int mode;
    private int strength;
    private boolean running;
    private List<Seat> seats = new ArrayList<>();

    @Nullable
    private transient View view;
    @Nullable
    private transient Battle battle;
    private final transient Set<UUID> viewers = new HashSet<>();
    private final transient Map<UUID, Integer> away = new HashMap<>();
    /** What each player has asked for in this tick. */
    private final transient Map<UUID, Integer> asked = new HashMap<>();
    /** Steps the battle makes in a tick: another number than one only for tests, and so are the next two. */
    private transient int haste = 1;
    @Nullable
    private transient BooleanSupplier until;
    @Nullable
    private transient Long dice;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(BoardComponent.class)
                .varInt("round", ESStateField.NET, b -> b.round, (b, v) -> b.round = v)
                .varInt("mode", ESStateField.NET, b -> b.mode, (b, v) -> b.mode = v)
                .varInt("strength", ESStateField.NET, b -> b.strength, (b, v) -> b.strength = v)
                .bool("running", ESStateField.NET, b -> b.running, (b, v) -> b.running = v)
                .utf("seats", ESStateField.NET, b -> Seat.save(b.seats), (b, v) -> b.seats = Seat.load(v));
    }

    // ---- what is so, on both sides

    /** Counts the battles, and the times somebody sat down to wait for one. */
    public int round() {
        return round;
    }

    public Mode mode() {
        return Mode.at(mode);
    }

    /** How well the computer plays here. */
    public Level strength() {
        return Level.values()[Math.clamp(strength, 0, Level.values().length - 1)];
    }

    /** Whether a battle goes on. */
    public boolean isRunning() {
        return running;
    }

    /** Whether somebody waits here for another player. */
    public boolean isWaiting() {
        return !running && !seats.isEmpty() && freeSide() != null;
    }

    public List<Seat> seats() {
        return seats;
    }

    /** The side {@code player} commands, or null for who looks on. */
    @Nullable
    public Side sideOf(Player player) {
        for (Seat seat : seats) {
            if (seat.has(player)) {
                return seat.side();
            }
        }
        return null;
    }

    /** The side that still has room for a player, or null. */
    @Nullable
    public Side freeSide() {
        if (seats.isEmpty()) {
            return null;
        }
        Side first = seats.getFirst().side();
        long own = seats.stream().filter(seat -> seat.side() == first).count();
        return own < mode().own ? first : seats.size() - own < mode().other ? first.other() : null;
    }

    public boolean mayJoin(Player player) {
        return sideOf(player) == null && freeSide() != null;
    }

    /** Whether {@code player} may begin another battle: nobody else is in the middle of one. */
    public boolean mayBegin(Player player) {
        return !running && !isWaiting() || seats.stream().allMatch(seat -> seat.has(player));
    }

    // ---- what players do, on the server

    private boolean isNear(ServerPlayer player, double within) {
        Entity host = hostEntity();
        return host != null && host.level() == player.level() && host.distanceToSqr(player) <= within * within;
    }

    /** Counts what {@code player} asks for: a changed client could send thousands in a tick, and the battle is everybody's. */
    private boolean isTooMuch(ServerPlayer player) {
        return asked.merge(player.getUUID(), 1, Integer::sum) > ASKS;
    }

    /** Does what {@code player} asks for, if they may. The numbers' meaning is the action's: see {@link BoardAct}. */
    public void act(ServerPlayer player, BoardAct.Action action, int a, int b, int c) {
        if (!isNear(player, action == BoardAct.Action.LOOK ? SEES : REACH) || isTooMuch(player)) {
            return;
        }
        switch (action) {
            case LOOK -> {
                viewers.add(player.getUUID());
                if (battle != null) {
                    battle.forget(player.getUUID());
                }
            }
            case BEGIN -> begin(player, Mode.at(a), b == 1 ? Side.MICE : Side.TOYS, Math.clamp(c, 0, Level.values().length - 1));
            case JOIN -> {
                if (mayJoin(player)) {
                    sit(Seat.of(player, freeSide()));
                    if (!running && freeSide() == null) {
                        start();
                    }
                    staff();
                }
            }
            case LEAVE -> leave(player.getUUID());
            case GIVE_UP -> {
                if (battle != null && sideOf(player) != null) {
                    battle.world().giveUp(sideOf(player));
                }
            }
        }
    }

    private void sit(Seat seat) {
        // state is told by comparing: a new list, not the old one changed
        List<Seat> now = new ArrayList<>(seats);
        now.add(seat);
        seats = now;
        markStateDirty();
    }

    private void begin(ServerPlayer player, Mode with, Side as, int level) {
        boolean again = !running && sideOf(player) != null && seats.size() > 1 && with == mode();
        if (!again && !mayBegin(player)) {
            return;
        }
        mode = with.ordinal();
        strength = level;
        if (!again) {
            seats = new ArrayList<>();
            if (with != Mode.WATCH) {
                sit(Seat.of(player, as));
            }
        }
        battle = null;
        running = false;
        // a second pair of hands may come later; an enemy has to be there
        if (with != Mode.DUEL || freeSide() == null) {
            start();
        } else {
            // the battle before is gone: clients let go of it by this
            round++;
        }
        markStateDirty();
    }

    private void start() {
        round++;
        running = true;
        away.clear();
        battle = new Battle(strength(), dice != null ? dice : level().getRandom().nextLong());
        dice = null;
        staff();
        markStateDirty();
    }

    /** The computer plays every side nobody sits at. */
    private void staff() {
        if (battle != null) {
            for (Side side : Side.values()) {
                battle.computer(side, seats.stream().noneMatch(seat -> seat.side() == side));
            }
        }
    }

    private void leave(UUID player) {
        List<Seat> now = new ArrayList<>(seats);
        if (!now.removeIf(seat -> seat.player().equals(player))) {
            return;
        }
        seats = now;
        if (now.isEmpty()) {
            battle = null;
            running = false;
        }
        staff();
        markStateDirty();
    }

    /** An order of {@code player} to their side. What stands against it, or null when it is taken or not theirs to give. */
    @Nullable
    public Refusal order(ServerPlayer player, int round, Order order) {
        Side side = sideOf(player);
        if (battle == null || side == null || round != this.round || !isNear(player, REACH) || isTooMuch(player)) {
            return null;
        }
        return battle.give(side, order);
    }

    /** The battle's world, on the server while there is one: for tests, and for who sets up a scene. */
    @Nullable
    public World world() {
        return battle == null ? null : battle.world();
    }

    /** For tests: lets the battle make so many steps in a tick. */
    public void setHaste(int steps) {
        haste = Math.max(0, steps);
        until = null;
    }

    /** For tests: the same until something is so, asked after every tick, and from there on none. */
    public void letPass(int steps, BooleanSupplier until) {
        setHaste(steps);
        this.until = until;
    }

    /** Whether the time given by {@link #letPass} still goes by. */
    public boolean isPassing() {
        return until != null && running;
    }

    /** For tests: the next battle's dice, so that it can be the same one again. */
    public void setDice(long seed) {
        dice = seed;
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        if (level().isClientSide()) {
            if (view == null && views != null) {
                view = views.apply(this);
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        asked.clear();
        for (Seat seat : seats) {
            Player player = level().getPlayerByUUID(seat.player());
            boolean here = player != null && hostEntity().distanceToSqr(player) < REACH * REACH;
            away.merge(seat.player(), here ? 0 : 1, (ticks, one) -> one == 0 ? 0 : ticks + 1);
            if (away.get(seat.player()) > AWAY) {
                away.remove(seat.player());
                leave(seat.player());
                break;
            }
        }
        if (battle == null) {
            return;
        }
        if (running) {
            battle.step(haste);
            if (until != null && until.getAsBoolean()) {
                setHaste(0);
            }
            if (battle.world().winner() != null) {
                running = false;
                markStateDirty();
            }
        }
        if (level().getGameTime() % 2 == 0 || !running) {
            battle.tell(hostEntity(), round, present());
        }
    }

    /** Those whose game shows the board, who are still about. */
    private List<ServerPlayer> present() {
        List<ServerPlayer> present = new ArrayList<>();
        for (ServerPlayer player : ((ServerLevel) level()).players()) {
            if (viewers.contains(player.getUUID()) && isNear(player, SEES)) {
                present.add(player);
            }
        }
        viewers.clear();
        present.forEach(player -> viewers.add(player.getUUID()));
        return present;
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
        battle = null;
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
