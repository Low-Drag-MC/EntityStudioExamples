package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.movement.instant.SetGravityEffect;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Score;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Wave;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A game being played in a room, on the server: who plays, what hunts them and what lies about, and which way it all
 * falls. It lives as long as somebody is in the room.
 */
public final class Round implements Match.Stage {

    /** Where the loose things are laid out, on whichever side is down as a game starts. */
    private static final float[][] CRATES = {{-10, -10}, {10, -10}, {-10, 10}, {10, 10}, {-10, 0}, {10, 0}, {0, -10}, {0, 10}};
    private static final float[][] BARRELS = {{-4, -9}, {4, 9}, {-9, 4}, {9, -4}};

    /** Where players come in, one after the other, with nothing between them and the ceiling. */
    private static final float[][] PLACES = {{5, 6}, {-5, 6}, {0, 6}, {5, -6}};

    /** What a player who went down gets up with, and what every wave gives back. */
    private static final float RISES_WITH = 50f;
    private static final float BETWEEN_WAVES = 40f;

    /** All that are being played, in any level. */
    private static final Set<Round> OPEN = Collections.newSetFromMap(new WeakHashMap<>());

    private final ArenaComponent arena;
    private final ServerLevel level;
    private final Random random = new Random();
    private final Match match = new Match(Wave.ALL, random);

    private final Map<UUID, ServerPlayer> players = new LinkedHashMap<>();
    /** Who went down since the last wave: to go out and come in again does not put them on their feet. */
    private final Set<UUID> broken = new HashSet<>();
    private final List<FoeComponent> foes = new ArrayList<>();
    private final List<StudioEntity> brought = new ArrayList<>();
    private boolean visited;

    private Side down = Side.FLOOR;
    /** The side that is about to be down, while a turn is on its way. */
    @Nullable
    private Side next;
    private int turnIn;
    private int recharge;
    /** Whose shot turned the room last. */
    @Nullable
    private UUID turnedBy;

    Round(ArenaComponent arena, ServerLevel level) {
        this.arena = arena;
        this.level = level;
        OPEN.add(this);
    }

    // ---- who plays ----

    /** Takes {@code player} into the room. The first to come starts the game. */
    public void enter(ServerPlayer player) {
        if (players.containsKey(player.getUUID())) {
            return;
        }
        float[] place = PLACES[players.size() % PLACES.length];
        players.put(player.getUUID(), player);
        visited = true;
        Door.goIn(player, arena, arena.toLevel(new Vector3d(place[0], 0.05, place[1])));
        if (!match.phase().isPlaying()) {
            startOver();
        }
    }

    /** Puts {@code player} back where they were, unless something has taken them out of the room already. */
    public void leave(ServerPlayer player) {
        if (players.remove(player.getUUID()) != null) {
            Door.giveBack(player, isInside(player));
        }
    }

    /** Out of whichever room {@code player} plays in. */
    static void leaveAny(ServerPlayer player) {
        OPEN.forEach(round -> round.leave(player));
    }

    /**
     * Whether {@code player} is in the room, and not only in its game. Measured at their middle, which a turn leaves where
     * it is, and with the walls counted in: however fast they go, that never comes to be in one.
     */
    boolean isInside(ServerPlayer player) {
        return !player.isRemoved()
                && player.level() == level
                && Room.contains(arena.toRoom(Mark.over(player, player.getBbHeight() / 2)), -Room.WALL);
    }

    public boolean plays(ServerPlayer player) {
        return players.containsKey(player.getUUID());
    }

    /** Whether all who came have gone. */
    boolean isLeft() {
        return visited && players.isEmpty();
    }

    /** From the first wave again, for everybody in the room. */
    public void startOver() {
        clearAway();
        turnNow(Side.FLOOR);
        recharge = 0;
        for (float[] at : CRATES) {
            lay(GravityExample.CRATE, at);
        }
        for (float[] at : BARRELS) {
            lay(GravityExample.BARREL, at);
        }
        broken.clear();
        kits().forEach(kit -> kit.rise(KitComponent.HEALTH));
        match.start(this);
    }

    void close() {
        new ArrayList<>(players.values()).forEach(this::leave);
        match.stop();
        clearAway();
        OPEN.remove(this);
    }

    private void clearAway() {
        brought.forEach(StudioEntity::discard);
        brought.clear();
        foes.clear();
    }

    public List<KitComponent> kits() {
        List<KitComponent> kits = new ArrayList<>();
        for (ServerPlayer player : players.values()) {
            KitComponent kit = ESEntityRuntime.find(player, KitComponent.class);
            if (kit != null) {
                kits.add(kit);
            }
        }
        return kits;
    }

    // ---- the tick ----

    void tick() {
        // died of something else, called away
        List.copyOf(players.values()).stream()
                .filter(player -> !player.isAlive() || !isInside(player))
                .forEach(this::leave);
        brought.removeIf(StudioEntity::isRemoved);
        for (FoeComponent foe : List.copyOf(foes)) {
            if (foe.hostEntity() == null || foe.hostEntity().isRemoved()) {
                // by something else than the game, which would wait for it for ever
                match.gone(foe.kind());
                strikeOff(foe);
            }
        }

        if (next != null && --turnIn <= 0) {
            turnNow(next);
            recharge = ArenaComponent.RECHARGE;
            arena.cue(Cue.TURNED, arena.toLevel(Room.MIDDLE_AT), arena.toLevel(Room.MIDDLE_AT), null, down.ordinal());
        } else if (recharge > 0) {
            recharge--;
        }

        List<KitComponent> kits = kits();
        int standing = 0;
        for (KitComponent kit : kits) {
            if (kit.join(arena) && broken.contains(kit.hostEntity().getUUID())) {
                kit.goDown();
            }
            pull(kit);
            standing += kit.isUp() ? 1 : 0;
        }
        // a player's kit is not built in the tick they come in
        match.tick(this, players.size(), kits.size() < players.size() ? 1 : standing);
    }

    // ---- the room turns ----

    public Side down() {
        return down;
    }

    /** What pulls at everything, blocks/s². */
    public Vector3f gravity() {
        return new Vector3f(down.down()).mul(Harm.GRAVITY);
    }

    public boolean isCharged() {
        return next == null && recharge == 0;
    }

    /** Turns the room so that {@code side} is down, in a moment. False while it cannot be, or when it is already. */
    public boolean turn(Side side, @Nullable ServerPlayer by, Vector3dc panel) {
        if (!isCharged() || side == down) {
            return false;
        }
        next = side;
        turnIn = ArenaComponent.TURN_DELAY;
        turnedBy = by == null ? null : by.getUUID();
        match.score().flipped();
        // theirs is on its way at once: the server and their own client turn them in the same frame
        kits().forEach(this::pull);
        arena.cue(Cue.PANEL, panel, panel, by, side.ordinal());
        return true;
    }

    private void turnNow(Side side) {
        down = side;
        next = null;
        kits().forEach(this::pull);
    }

    /** Has the player fall as the room does, or is about to. */
    private void pull(KitComponent kit) {
        Side towards = next == null ? down : next;
        MovementComponent mover = ESEntityRuntime.drivingMover(kit.hostEntity());
        if (mover != null && kit.pulledTo() != towards) {
            Vector3fc g = new Vector3f(towards.down()).mul(Harm.GRAVITY);
            if (mover.scheduleInstantEffectAsAuthority(SetGravityEffect.of(g.x(), g.y(), g.z()))) {
                kit.pulledTo(towards);
            }
        }
    }

    // ---- what the game brings ----

    @Override
    public void ready(int number) {
        broken.clear();
        for (KitComponent kit : kits()) {
            if (kit.isUp()) {
                kit.heal(number == 1 ? KitComponent.HEALTH : BETWEEN_WAVES);
            } else {
                kit.rise(RISES_WITH);
            }
        }
        if (number > 1) {
            refill();
        }
        say(Cue.READY, number);
    }

    @Override
    public void begins(int number) {
        say(Cue.WAVE, number);
    }

    @Override
    public void over(boolean won) {
        say(won ? Cue.WON : Cue.LOST, 0);
        foes.forEach(FoeComponent::giveUp);
    }

    private void say(Cue cue, int number) {
        arena.cue(cue, arena.toLevel(Room.MIDDLE_AT), arena.toLevel(Room.MIDDLE_AT), null, number);
    }

    @Override
    public void enter(FoeKind kind) {
        switch (kind) {
            case WALKER -> spawn(GravityExample.WALKER, freePlace(0.05f, 0.8), tree -> {});
            case DRONE -> spawn(GravityExample.DRONE, freePlace(FoeKind.HOVER, 0.8), tree -> {});
            // from above
            case GENERAL -> spawn(GravityExample.GENERAL, freePlace(8f, 2), tree -> {});
        }
    }

    /** Two out of the General's mouth at {@code from}, one to either side. */
    void spew(Vector3dc from, Vector3fc aside) {
        for (int side : new int[] {-1, 1}) {
            StudioEntity body = spawn(GravityExample.WALKER, from, tree -> {
                WalkerComponent walker = tree.getComponentInChildren(WalkerComponent.class);
                if (walker != null) {
                    walker.flung();
                }
            });
            WalkerComponent walker = body == null ? null : ESEntityRuntime.find(body, WalkerComponent.class);
            if (walker != null) {
                match.joined();
                walker.push(new Vector3f(aside).mul(5.5f * side).add(new Vector3f(down.up()).mul(6f)));
            }
        }
    }

    /** Off the list, and with the General everybody else. */
    private void strikeOff(FoeComponent foe) {
        foes.remove(foe);
        if (foe.kind() == FoeKind.GENERAL) {
            rout();
        }
    }

    /** The General is in pieces: whoever is left follows them, one after the other. */
    private void rout() {
        int after = 8;
        for (FoeComponent foe : foes) {
            foe.breakIn(after += 5);
        }
    }

    /** What is loose within {@code reach} of {@code at}. */
    List<LooseComponent> loose(Vector3dc at, float reach) {
        return brought.stream()
                .map(entity -> ESEntityRuntime.find(entity, LooseComponent.class))
                .filter(loose -> loose != null && loose.feet().distance(at) < reach)
                .toList();
    }

    /** The barrels that went off since, back in their places. */
    private void refill() {
        long about = brought.stream()
                .map(entity -> ESEntityRuntime.find(entity, LooseComponent.class))
                .filter(loose -> loose != null && loose.kind == LooseComponent.Kind.BARREL)
                .count();
        for (int i = 0; i < BARRELS.length - about; i++) {
            lay(GravityExample.BARREL, BARRELS[i]);
        }
    }

    private void lay(ResourceLocation prefab, float[] at) {
        spawn(prefab, arena.toLevel(new Vector3d(Room.on(down, at[0], at[1], 0.6f))), tree -> {});
    }

    /** A place {@code high} over the side that is down, {@code clear} of the cover and as far as may be from every player. */
    private Vector3d freePlace(float high, double clear) {
        Vector3d best = null;
        double farthest = -1;
        float reach = Room.HALF - 2;
        for (int i = 0; i < 24; i++) {
            float along = down.down().y() != 0f ? reach : Room.HEIGHT / 2 - 2;
            Vector3d at = new Vector3d(Room.on(
                    down, (random.nextFloat() * 2 - 1) * reach, (random.nextFloat() * 2 - 1) * along, high));
            Vector3d body = new Vector3d(down.up()).add(at);
            if (!Room.isClear(body, clear)) {
                continue;
            }
            Vector3d place = arena.toLevel(at);
            double near = players.values().stream()
                    .mapToDouble(player -> player.distanceToSqr(place.x, place.y, place.z))
                    .min()
                    .orElse(0);
            if (near > farthest) {
                farthest = near;
                best = place;
            }
        }
        return best != null ? best : arena.toLevel(new Vector3d(Room.on(down, 9, 4, high)));
    }

    /** A body of the game's, gone with it, {@code before} run on its tree before it ticks. Null when its prefab is missing. */
    @Nullable
    public StudioEntity spawn(ResourceLocation prefab, Vector3dc at, Consumer<ESObject> before) {
        StudioEntity body = StudioEntities.spawn(
                level,
                prefab,
                new Vec3(at.x(), at.y(), at.z()),
                new Quaternionf(),
                StudioEntities.Options.DEFAULT,
                tree -> {
                    Resident resident = tree.root().getComponentInChildren(Resident.class);
                    if (resident != null) {
                        resident.moveIn(this);
                    }
                    before.accept(tree.root());
                });
        if (body != null) {
            brought.add(body);
        }
        return body;
    }

    void add(FoeComponent foe) {
        foes.add(foe);
    }

    public List<FoeComponent> foes() {
        return foes;
    }

    ArenaComponent arena() {
        return arena;
    }

    Random random() {
        return random;
    }

    public Match match() {
        return match;
    }

    // ---- harm ----

    /** {@code player} is on the ground until the next wave. */
    void wentDown(ServerPlayer player) {
        broken.add(player.getUUID());
    }

    void killed(FoeComponent foe, Harm.Cause cause, @Nullable ServerPlayer by) {
        int worth = match.killed(foe.kind(), cause);
        Vector3d at = foe.middle();
        arena.cue(Cue.FOE_DIED, at, at, by, cause.isGravity() ? -worth : worth);
        strikeOff(foe);
        if (cause.isGravity() && turnedBy != null) {
            kits().stream()
                    .filter(kit -> kit.isUp() && kit.hostEntity().getUUID().equals(turnedBy))
                    .forEach(kit -> kit.heal(Score.HEALS));
        }
    }

    /** Hurts the foes about {@code at}, and throws what is loose. The players it leaves alone. */
    void burst(Cue shown, Vector3dc at, float damage, Harm.Cause cause, @Nullable ServerPlayer by) {
        arena.cue(shown, at, at, by, Weapon.BURST_RADIUS);
        for (FoeComponent foe : List.copyOf(foes)) {
            Vector3d middle = foe.middle();
            float distance = Math.max(0f, (float) middle.distance(at) - foe.radius());
            float harm = Harm.burst(distance, Weapon.BURST_RADIUS, damage);
            if (harm > 0f) {
                foe.push(away(at, middle, distance));
                foe.hurt(harm, cause, by);
            }
        }
        for (StudioEntity entity : List.copyOf(brought)) {
            LooseComponent loose = ESEntityRuntime.find(entity, LooseComponent.class);
            if (loose != null) {
                float distance = (float) loose.feet().distance(at);
                if (distance > 0.01f && distance < Weapon.BURST_RADIUS) {
                    loose.push(away(at, loose.feet(), distance));
                    loose.caughtInBurst(by);
                }
            }
        }
    }

    private static Vector3f away(Vector3dc from, Vector3dc to, float distance) {
        Vector3f away = Reach.way(from, to);
        if (away.lengthSquared() < 1e-6f) {
            return away.zero();
        }
        return away.normalize(Weapon.BURST_PUSH * (1f - distance / Weapon.BURST_RADIUS));
    }

    @Nullable
    ServerPlayer player(@Nullable UUID id) {
        return id == null ? null : players.get(id);
    }

    /** Who turned the room last, for what falls because of it. */
    @Nullable
    ServerPlayer turnedBy() {
        return player(turnedBy);
    }
}
