package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.band.rules.Bests;
import com.lowdragmc.esexamples.ai_playground.band.rules.Grade;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * The stage: which show goes on and since when, who plays in it and how well, and what the crowd makes of it. The server
 * says when a song begins; each client plays it, and judges its own player, by its own clock, as notes are far finer than
 * ticks. What it is all shown by is the {@link View}'s.
 */
public final class StageComponent extends ESComponent {

    public static final String TYPE = BandExample.NS + ":stage";

    /** What shows the stage on a client. */
    public interface View {
        /** Each client tick, and each frame: {@code seconds} since the last. */
        void tick();

        void frame(float seconds);

        /** The stage is gone from here. */
        void close();
    }

    /** What goes on. */
    public enum Phase {
        /** The shell is shut, and the snail before it waits for somebody to choose a song. */
        CLOSED,
        /** It opens, night falls, and whoever likes may still join in. */
        OPENING,
        PLAYING,
        /** The song is over and the band bows. */
        BOWS,
        /** The crowd has had enough. */
        BOOED,
        /** The show is over, and the next may begin at once. */
        OPEN
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<StageComponent, View> views;

    public static final int MOST_PLAYERS = 4;
    /** From how far off one can play along. */
    public static final double REACH = 26;
    /** How long it takes from the choice of a song to its beginning, in ticks: with the shell shut, and with it open. */
    public static final int OPENS = 160;
    public static final int GOES_ON = 80;
    /** How long before its beginning one can still join in. */
    private static final int JOINS = 20;
    /** How long the bows and the boos take, and how soon after them the next show may be chosen. */
    public static final int BOWS = 170;
    public static final int BOOS = 130;
    private static final int AGAIN = 50;
    /** How long the shell stays open for a next show. */
    private static final int WAITS = 20 * 30;
    /** By how many seconds a player's song may be ahead of the level's time. */
    private static final float AHEAD = 1f;
    /** How many keys a second fingers can press for nothing, and how many of them count in one report. */
    private static final int STRAYS = 20;
    private static final int MOST_STRAYS = 40;

    private Phase phase = Phase.CLOSED;
    /** Since when, and the time at which the song's first second is: both in the level's time. */
    private int since = -10_000;
    private int songAt;
    private int song;
    private int show;
    private float mood = Mood.BEGINS;
    private final List<Player> players = new ArrayList<>();
    private final Bests bests = new Bests();

    @Nullable
    private transient View view;
    /** Client: whether the server has said what goes on here. */
    private transient boolean told;
    /** Client: where the view shows the stage, and where the stage was a tick ago. */
    @Nullable
    private transient Place shown;
    @Nullable
    private transient Place rested;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        int net = ESStateField.NET;
        builder.as(StageComponent.class)
                .varInt("phase", net, s -> s.phase.ordinal(), (s, v) -> s.phase = Phase.values()[v])
                .varInt("since", net, s -> s.since, (s, v) -> s.since = v)
                .varInt("songAt", net, s -> s.songAt, (s, v) -> s.songAt = v)
                .varInt("song", net, s -> s.song, (s, v) -> s.song = v)
                .varInt("show", net, s -> s.show, (s, v) -> s.show = v)
                .f32("mood", net, s -> s.mood, (s, v) -> s.mood = v)
                .utf("players", net, StageComponent::savePlayers, StageComponent::loadPlayers)
                .utf("bests", net | ESStateField.SAVE, s -> s.bests.save(), (s, v) -> s.bests.load(v));
    }

    @Override
    protected void onStateReceived(long frame) {
        told = true;
    }

    private String savePlayers() {
        return String.join(";", players.stream().map(Player::save).toList());
    }

    private void loadPlayers(String text) {
        players.clear();
        if (!text.isEmpty()) {
            for (String each : text.split(";")) {
                players.add(Player.load(each));
            }
        }
    }

    // ---- what is so, on both sides

    public Phase phase() {
        return phase;
    }

    /** How long the phase has gone on, in ticks. */
    public int elapsed() {
        return time() - since;
    }

    /** The song's number among {@link Songs#IDS}: the one played, or played last. */
    public int songNumber() {
        return song;
    }

    public Song song() {
        return Songs.of(song);
    }

    /** The level's time at which the song's first second is. */
    public int songAt() {
        return songAt;
    }

    /**
     * Which show it is, or was last. One may end and the next begin between two looks of a client, which sees the same
     * {@link #phase} then.
     */
    public int showNumber() {
        return show;
    }

    public float mood() {
        return mood;
    }

    public List<Player> players() {
        return List.copyOf(players);
    }

    @Nullable
    public Player player(UUID id) {
        for (Player player : players) {
            if (player.id.equals(id)) {
                return player;
            }
        }
        return null;
    }

    /** The most points {@code player} has had for a song, or 0. */
    public int best(UUID player, int song, Level level) {
        return bests.of(key(player, song, level));
    }

    private static String key(UUID player, int song, Level level) {
        return player + "/" + Songs.IDS.get(song) + "/" + level.id();
    }

    public Place place() {
        return Place.of(owner().root().tree());
    }

    /** Whether a song may be chosen now. */
    public boolean canStart() {
        return switch (phase) {
            case CLOSED, OPEN -> true;
            case BOWS, BOOED -> elapsed() >= AGAIN;
            default -> false;
        };
    }

    /** Whether who does not play yet may still do. */
    public boolean canJoin() {
        return phase == Phase.OPENING && time() < songAt - JOINS && here() < MOST_PLAYERS;
    }

    /** How many play and have not left. */
    private int here() {
        return (int) players.stream().filter(each -> !each.left).count();
    }

    /** Whether {@code who} is where one can play from, and as somebody who can. */
    public boolean reaches(net.minecraft.world.entity.player.Player who) {
        Entity host = hostEntity();
        return host != null && host.level() == who.level() && host.distanceToSqr(who) <= REACH * REACH && !who.isSpectator();
    }

    private int time() {
        return (int) level().getGameTime();
    }

    // ---- what players do, on the server

    /** Does what {@code who} asks for, if they may. What the numbers are is the action's: see {@link BandAct}. */
    public void act(ServerPlayer who, BandAct.Action action, List<Integer> numbers) {
        // one can leave from anywhere
        if (!reaches(who) && action != BandAct.Action.LEAVE) {
            return;
        }
        Player player = player(who.getUUID());
        int first = BandAct.number(numbers, 0);
        switch (action) {
            case START -> {
                int level = BandAct.number(numbers, 1);
                if (canStart() && first >= 0 && first < Songs.IDS.size() && level >= 0 && level < Level.values().length) {
                    start(first);
                    enter(who, Level.values()[level]);
                }
            }
            case JOIN -> {
                if (canJoin() && (player == null || player.left) && first >= 0 && first < Level.values().length) {
                    players.removeIf(each -> each.left);
                    enter(who, Level.values()[first]);
                }
            }
            case LEAVE -> {
                if (player != null) {
                    leave(player);
                }
            }
            case REPORT -> {
                if (player != null && !player.left && phase == Phase.PLAYING) {
                    report(player, numbers);
                }
            }
            case CROAK -> {
                if (player != null && !player.left && phase == Phase.PLAYING && player.croaks < time()) {
                    player.croaks = time() + Math.round(20 * Tally.CROAKS);
                }
            }
        }
        markStateDirty();
    }

    private void start(int number) {
        boolean open = phase != Phase.CLOSED;
        show++;
        song = number;
        players.clear();
        mood = Mood.BEGINS;
        go(Phase.OPENING);
        songAt = since + (open ? GOES_ON : OPENS);
    }

    private void enter(ServerPlayer who, Level level) {
        // a name is written between commas
        players.add(new Player(who.getUUID(), who.getGameProfile().getName().replaceAll("[,;]", ""), who.getId(), level));
    }

    private void leave(Player player) {
        player.left = true;
        if ((phase == Phase.OPENING || phase == Phase.PLAYING) && players.stream().allMatch(each -> each.left)) {
            go(Phase.OPEN);
        }
    }

    private void report(Player player, List<Integer> numbers) {
        List<Note> chart = song().chart(player.level);
        // nobody has hit or missed what has not come yet, nor the same note twice
        int due = Tally.due(chart, (time() - songAt) / 20f + AHEAD);
        int untold = Math.max(0, due - player.told);
        int[] now = new int[5];
        for (int i = 0; i < 4; i++) {
            now[i] = Math.clamp(BandAct.number(numbers, i), 0, untold);
            untold -= now[i];
            player.told += now[i];
        }
        int ticks = time() - Math.max(player.toldAt, songAt);
        now[4] = Math.clamp(BandAct.number(numbers, 4), 0, Math.min(MOST_STRAYS, STRAYS * ticks / 20));
        player.toldAt = time();
        // double for every note is as much as there can be
        player.score = Math.max(player.score, Math.min(BandAct.number(numbers, 5), 2 * Tally.most(chart.subList(0, due))));
        player.row = Math.clamp(BandAct.number(numbers, 6), 0, due);
        player.longest = Math.max(player.longest, Math.min(BandAct.number(numbers, 7), due));
        mood = Mood.after(
                mood, player.level, now[Grade.PERFECT.ordinal()], now[Grade.GOOD.ordinal()], now[Grade.OK.ordinal()], now[3], now[4], here());
        if (Mood.isOver(mood, player.level)) {
            keep();
            go(Phase.BOOED);
        }
    }

    /** Remembers who was better than ever. */
    private void keep() {
        for (Player player : players) {
            if (!player.left && player.score > 0) {
                bests.add(key(player.id, song, player.level), player.score);
            }
        }
    }

    private void go(Phase to) {
        phase = to;
        since = time();
        markStateDirty();
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        if (level().isClientSide()) {
            moved();
            // not before one knows what goes on: a view begins in the middle of it
            if (view == null && told && views != null) {
                view = views.apply(this);
                shown = place();
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        for (Player player : players) {
            net.minecraft.world.entity.player.Player body = level().getPlayerByUUID(player.id);
            if (!player.left && (body == null || !body.isAlive() || !reaches(body))) {
                leave(player);
                markStateDirty();
            }
        }
        switch (phase) {
            case CLOSED -> {}
            case OPENING -> {
                if (time() >= songAt) {
                    go(Phase.PLAYING);
                }
            }
            case PLAYING -> {
                if (time() >= songAt + Math.round(20 * song().length())) {
                    keep();
                    go(Phase.BOWS);
                }
            }
            case BOWS -> {
                if (elapsed() >= BOWS) {
                    go(Phase.OPEN);
                }
            }
            case BOOED -> {
                if (elapsed() >= BOOS) {
                    go(Phase.OPEN);
                }
            }
            case OPEN -> {
                if (elapsed() >= WAITS) {
                    go(Phase.CLOSED);
                }
            }
        }
    }

    /** Client: between two shows, a stage that was moved and has come to rest is shown anew where it is. */
    private void moved() {
        Place now = place();
        if (view != null && (phase == Phase.CLOSED || phase == Phase.OPEN) && !now.isLike(shown) && now.isLike(rested)) {
            view.close();
            view = null;
        }
        rested = now;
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
