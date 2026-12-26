package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Strokes;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The server's half of a bottle: a voyage, the players in it, and what those who look on are told of it. */
public final class Game {

    /** News go out every so many ticks. */
    private static final int EVERY = 2;
    /** So near the jetty one steps from the boat onto it. */
    private static final float STEP = 3.2f;
    /** So far off its place in the bottle a player was taken away by something else. */
    private static final float TAKEN = 12f;
    /** So deep under the pier's edge one has fallen in. */
    private static final float WET = -0.5f;
    /** What a client shows is so old at the least, and so much of its delay is made good at the most, milliseconds. */
    private static final int BEHIND = 150;
    private static final int MOST = 400;

    private final BottleComponent bottle;
    private final Place place;
    private final int number;
    private final Voyage voyage;
    private final Strokes[] strokes = {new Strokes(), new Strokes()};
    private final UUID[] crew = new UUID[Voyage.FISHERS];
    private final String[] names = new String[Voyage.FISHERS];
    /** Where each was a tick ago. */
    private final Vec3[] were = new Vec3[Voyage.FISHERS];
    private final Report.Known known = new Report.Known();
    private final Set<UUID> viewers = new HashSet<>();
    private final Set<UUID> anew = new HashSet<>();
    private final List<Moment> moments = new ArrayList<>();
    /** What went out, bytes, for who measures. */
    private long sent;

    Game(BottleComponent bottle, Place place, int number, long seed) {
        this.bottle = bottle;
        this.place = place;
        this.number = number;
        voyage = new Voyage(seed);
    }

    public Voyage voyage() {
        return voyage;
    }

    public long sent() {
        return sent;
    }

    Chart chart() {
        return Chart.of(number, voyage, crew, names);
    }

    boolean isEmpty() {
        for (UUID one : crew) {
            if (one != null) {
                return false;
            }
        }
        return true;
    }

    /** The number {@code player} fishes under, or −1. */
    public int who(UUID player) {
        for (int i = 0; i < crew.length; i++) {
            if (player.equals(crew[i])) {
                return i;
            }
        }
        return -1;
    }

    @Nullable
    private ServerPlayer player(int who) {
        return crew[who] == null ? null : (ServerPlayer) level().getPlayerByUUID(crew[who]);
    }

    private ServerLevel level() {
        return (ServerLevel) bottle.level();
    }

    // ---- what players ask for

    void look(ServerPlayer player) {
        viewers.add(player.getUUID());
        anew.add(player.getUUID());
    }

    boolean enter(ServerPlayer player) {
        if (who(player.getUUID()) >= 0) {
            return true;
        }
        Fisher one = voyage.enter();
        if (one == null) {
            return false;
        }
        crew[one.who] = player.getUUID();
        were[one.who] = null;
        names[one.who] = player.getGameProfile().getName().replaceAll("[;,/]", "");
        Door.goIn(player, place);
        one.eye.set(place.rules(player.getEyePosition()));
        return true;
    }

    void leave(ServerPlayer player, boolean moves) {
        int who = who(player.getUUID());
        if (who >= 0) {
            voyage.leave(who);
            crew[who] = null;
            player.stopRiding();
            Door.giveBack(player, moves);
        }
    }

    void act(ServerPlayer player, Action action, int what, float much) {
        int who = who(player.getUUID());
        if (who < 0) {
            return;
        }
        Fisher one = voyage.fishers[who];
        switch (action) {
            case BOARD -> board(player, one, Math.floorMod(what, 2));
            case ASHORE -> ashore(player, one);
            case CAST -> voyage.cast(who, much);
            case LURE -> voyage.choose(who, LureKind.at(what));
            case DEPTH -> voyage.depth(who, much);
            case TWITCH -> voyage.twitch(who);
            case STRIKE -> voyage.strike(who, what);
            case WEIGH -> {
                if (isAtCounter(one)) {
                    voyage.weigh(who);
                }
            }
            case BUY -> {
                if (isAtCounter(one)) {
                    voyage.buy(who, Ware.at(what));
                }
            }
            case PLUCK -> voyage.pluck(who);
            default -> {
            }
        }
    }

    private static boolean isAtCounter(Fisher one) {
        // a little farther than the client asks for: one walks on meanwhile
        return one.boat < 0 && one.eye.distance(Bottle.COUNTER.x, Bottle.COUNTER.y + 1.2f, Bottle.COUNTER.z) < Bottle.COUNTER_REACH + 1.5f;
    }

    private void board(ServerPlayer player, Fisher one, int boat) {
        Hull hull = voyage.boats[boat];
        float far = (float) Math.hypot(one.eye.x - hull.x, one.eye.z - hull.z);
        if (one.boat >= 0 ? one.boat != boat : far > STEP + 1.2f) {
            return;
        }
        // who is in it already changes the seat
        int seat = one.boat == boat ? 1 - one.seat : 0;
        if (voyage.board(one.who, boat, seat)) {
            if (one.seat == 0) {
                strokes[boat].clear();
            }
            if (player.getVehicle() != bottle.hostEntity()) {
                player.startRiding(bottle.hostEntity(), true);
            }
        }
    }

    /** Out of the boat: onto the jetty if that is beside it, else through the water, which is no more than a wet moment. */
    private void ashore(ServerPlayer player, Fisher one) {
        if (one.boat < 0) {
            return;
        }
        Hull hull = voyage.boats[one.boat];
        voyage.goAshore(one.who);
        player.stopRiding();
        float x = Math.clamp(hull.x, -Bottle.JETTY_HALF + 0.5f, Bottle.JETTY_HALF - 0.5f);
        float z = Math.clamp(hull.z, 2f, Bottle.JETTY_TO - 0.5f);
        if (Math.hypot(hull.x - x, hull.z - z) < STEP) {
            Door.ashore(player, place, x, z, (float) Math.PI);
        } else {
            wet(player, one, hull.x, hull.z);
        }
    }

    private void wet(ServerPlayer player, Fisher one, float x, float z) {
        moments.add(new Moment(Moment.Type.SPLASH, one.who, 0, 1f, new Vector3f(x, 0f, z)));
        Door.ashore(player, place, Bottle.ENTRY.x, Bottle.ENTRY.z, 0f);
    }

    void hands(ServerPlayer player, Hands hands) {
        int who = who(player.getUUID());
        if (who < 0 || !Float.isFinite(hands.yaw()) || !Float.isFinite(hands.pitch())) {
            return;
        }
        Fisher one = voyage.fishers[who];
        one.yaw = hands.yaw();
        one.pitch = Math.clamp(hands.pitch(), -1.6f, 1.6f);
        one.pulls = hands.has(Hands.REELS);
        one.gives = hands.has(Hands.GIVES);
        if (hands.stroke() > 0 && one.boat >= 0 && one.seat == 0) {
            strokes[one.boat].hear(hands.stroke(), hands.ahead(), hands.turn());
        }
    }

    // ---- every tick

    void tick() {
        for (int i = 0; i < crew.length; i++) {
            Fisher one = voyage.fishers[i];
            ServerPlayer player = player(i);
            if (one == null) {
                continue;
            }
            if (player == null || player.isRemoved()) {
                voyage.leave(i);
                crew[i] = null;
                continue;
            }
            if (isTaken(player, one)) {
                leave(player, false);
                continue;
            }
            if (one.boat < 0) {
                if (player.isPassenger()) {
                    // the boat went down under them
                    player.stopRiding();
                    wet(player, one, one.eye.x, one.eye.z);
                }
                one.eye.set(place.rules(player.getEyePosition()));
                Vector3f feet = place.rules(player.position());
                if (feet.y < WET || !place.isInside(player.position(), 0.6f)) {
                    wet(player, one, feet.x, feet.z);
                }
            }
        }
        for (int i = 0; i < 2; i++) {
            if (voyage.sunk[i] > 0) {
                continue;
            }
            int rower = rower(i);
            if (rower >= 0) {
                ServerPlayer player = player(rower);
                voyage.ahead[i] = player == null ? 0f : Math.min(MOST, player.connection.latency() + BEHIND) / 1000f;
                strokes[i].step(voyage, i);
            } else {
                voyage.row(i, 0, 0);
            }
        }
        voyage.step();
        moments.addAll(voyage.news);
        voyage.news.clear();
        if (voyage.tick % EVERY == 0) {
            tell();
        }
    }

    /** Whether a command or a warp took {@code player} off, who stays where that put them. */
    private boolean isTaken(ServerPlayer player, Fisher one) {
        Vec3 at = player.position();
        Vec3 before = were[one.who];
        were[one.who] = at;
        if (one.boat < 0) {
            return !place.isInside(at, TAKEN);
        }
        return before != null && at.distanceTo(before) > TAKEN && at.distanceTo(place.level(one.eye)) > TAKEN;
    }

    /** Who rows that boat, or −1. */
    private int rower(int boat) {
        for (Fisher one : voyage.fishers) {
            if (one != null && one.boat == boat && one.seat == 0) {
                return one.who;
            }
        }
        return -1;
    }

    private void tell() {
        List<ServerPlayer> here = new ArrayList<>();
        viewers.removeIf(viewer -> {
            Player player = level().getPlayerByUUID(viewer);
            if (player instanceof ServerPlayer at && at.distanceToSqr(bottle.hostEntity()) < 128 * 128) {
                here.add(at);
                return false;
            }
            return true;
        });
        byte[] bytes = Report.write(voyage, strokes, known, moments);
        SeaNews news = new SeaNews(bottle.hostEntity().getId(), bytes);
        for (ServerPlayer player : here) {
            if (anew.remove(player.getUUID())) {
                PacketDistributor.sendToPlayer(player, new SeaNews(news.bottle(), Report.write(voyage, strokes, null, moments)));
            } else {
                PacketDistributor.sendToPlayer(player, news);
                sent += bytes.length;
            }
        }
        anew.clear();
        moments.clear();
    }
}
