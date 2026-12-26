package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.EntityLifecycle;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.EndPlayReason;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Act;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Cheer;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Clutch;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Tuning;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The arcade in a level: whose turn it is, the round, and on the server the machine itself ({@link Arcade}). What moves in it
 * goes to those who watch as a message a tick; all else is this component's state.
 */
public final class ClawComponent extends ESComponent {

    public static final String TYPE = ClawExample.NS + ":arcade";

    /** What shows the arcade on a client. */
    public interface View {
        /** Each client tick, and each frame: {@code seconds} since the last. */
        void tick();

        void frame(float seconds);

        /** What the server has sent of the machine. */
        void moves(byte[] frame);

        /** The arcade is gone from here. */
        void close();
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<ClawComponent, View> views;

    /** Within this one is a guest, who sees the round's coins; further off than this nobody is sent anything. */
    private static final double GUESTS = 14;
    private static final double SEEN = 64;
    private static final String WORN = "es_examples_claw_guest";
    /** Who has the levers and does not put a coin in while others wait, loses them after so many ticks. */
    private static final int IDLES = 20 * 20;
    /** Prizes further off than this the round does not wait for. */
    public static final double NEAR = 20;

    private final Round round = new Round();
    /** Counts the rounds: a prize belongs to the one it was won in. */
    private int rounds;
    private int driver = -1;
    /** Who waits for the levers, by entity, in turn. */
    private final List<Integer> line = new ArrayList<>();
    private Mood mood = Mood.SLEEPY;
    private int lookAt = Clutch.AWAY;
    private Happening happening = Happening.NONE;
    /** In hundredths of what it takes to tilt. */
    private int tilt;
    /** The machine's tick at which cheering began, or -1. */
    private int cheers = -1;
    private int spirit;
    private int resolve;

    @Nullable
    private transient View view;
    @Nullable
    private transient Arcade arcade;
    private transient Phase lastPhase = Phase.IDLE;
    private transient int idles;
    private transient int ticks;
    /** How far off the nearest is who sees the machine, and who may play, squared. */
    private transient double nearest;
    private transient double nearestGuest;
    /** Who has the machine's moves sent, and whether they were near enough to get the last. */
    private final transient Map<UUID, Boolean> watchers = new HashMap<>();
    private final transient Set<UUID> guests = new HashSet<>();
    /** Bytes sent to one who watches, since the arcade is there. */
    private transient long sent;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        int net = ESStateField.NET;
        int kept = net | ESStateField.SAVE;
        builder.as(ClawComponent.class)
                .utf("round", kept, c -> save(c.round), (c, v) -> c.load(v))
                .varInt("rounds", kept, c -> c.rounds, (c, v) -> c.rounds = v)
                .varInt("driver", net, c -> c.driver, (c, v) -> c.driver = v)
                .utf("line", net, ClawComponent::saveLine, ClawComponent::loadLine)
                .varInt("mood", net, c -> c.mood.ordinal(), (c, v) -> c.mood = Mood.values()[v])
                .varInt("lookAt", net, c -> c.lookAt, (c, v) -> c.lookAt = v)
                .varInt("happening", net, c -> c.happening.ordinal(), (c, v) -> c.happening = Happening.values()[v])
                .varInt("tilt", net, c -> c.tilt, (c, v) -> c.tilt = v)
                .varInt("cheers", net, c -> c.cheers, (c, v) -> c.cheers = v)
                .varInt("spirit", net, c -> c.spirit, (c, v) -> c.spirit = v)
                .varInt("resolve", net, c -> c.resolve, (c, v) -> c.resolve = v);
    }

    private static String save(Round round) {
        return round.coins() + " " + round.tries() + " " + round.wins() + " " + round.shelf() + " " + round.best() + " "
                + round.state().ordinal();
    }

    private void load(String text) {
        load(round, text);
        // what was saved may come after the first tick
        if (arcade != null) {
            load(arcade.round, text);
        }
    }

    private static void load(Round round, String text) {
        try {
            String[] all = text.split(" ");
            int[] n = new int[6];
            for (int i = 0; i < n.length; i++) {
                n[i] = Integer.parseInt(all[i]);
            }
            round.load(n[0], n[1], n[2], n[3], n[4], Round.State.values()[n[5]]);
        } catch (RuntimeException e) {
            // of another version: the round begins anew
        }
    }

    private String saveLine() {
        StringBuilder out = new StringBuilder();
        line.forEach(id -> out.append(id).append(' '));
        return out.toString();
    }

    private void loadLine(String text) {
        line.clear();
        for (String id : text.split(" ")) {
            if (!id.isEmpty()) {
                line.add(Integer.parseInt(id));
            }
        }
    }

    // ---- what is so, on both sides

    public Round round() {
        return arcade != null ? arcade.round : round;
    }

    /** Which round this is, counted from 0. */
    public int rounds() {
        return rounds;
    }

    /** Who has the levers, by entity, or -1. */
    public int driver() {
        return driver;
    }

    public List<Integer> line() {
        return line;
    }

    public Mood mood() {
        return mood;
    }

    /** What the claw looks at: see {@link Clutch}. */
    public int lookAt() {
        return lookAt;
    }

    public Happening happening() {
        return happening;
    }

    /** 0 to 1, where it tilts. */
    public float tilt() {
        return tilt / 100f;
    }

    /** The machine's tick at which the first beat was, or -1 while nobody has to cheer. */
    public int cheers() {
        return cheers;
    }

    /** What cheering has brought, 0 to 1. */
    public float spirit() {
        return spirit / 100f;
    }

    /** How set Clutch is on the Big One: 0, and more for each time it has lost it, up to {@link Cheer#RESOLVED}. */
    public int resolve() {
        return resolve;
    }

    public Place place() {
        return Place.of(owner().root().tree());
    }

    @Nullable
    public View view() {
        return view;
    }

    /** The machine, on the server, while anybody is near enough to see it. */
    @Nullable
    public Arcade arcade() {
        return arcade;
    }

    public long sent() {
        return sent;
    }

    public boolean isNear(Player player, Vector3fc at, float within) {
        return place().local(player.position().add(0, 1, 0)).distance(at) < within;
    }

    // ---- what guests do, on the server

    /** Does what {@code player} asks for, if they may. */
    public void act(ServerPlayer player, Act act) {
        Entity host = hostEntity();
        if (arcade == null || host == null || host.level() != player.level() || player.distanceToSqr(host) > SEEN * SEEN) {
            return;
        }
        boolean here = isNear(player, ClawRoom.DESK, ClawRoom.AT_DESK) && !player.isSpectator();
        switch (act.action()) {
            case WATCH -> {
                watchers.put(player.getUUID(), true);
                send(player, arcade.frame(true).write());
            }
            case STEP_UP -> {
                if (here && driver != player.getId() && !line.contains(player.getId())) {
                    line.add(player.getId());
                }
            }
            case STEP_BACK -> stepsBack(player.getId());
            case NUDGE -> {
                if (here && Math.abs(act.x()) + Math.abs(act.z()) > 0.01f) {
                    arcade.nudge(act.x(), act.z());
                }
            }
            case CLAP -> {
                if (isNear(player, ClawRoom.DESK, ClawRoom.AT_DESK * 2) && player.isAlive() && !player.isSpectator()) {
                    arcade.clap(act.number(), act.x());
                }
            }
            case PLACE -> {
                PrizeComponent prize = PrizeComponent.heldBy(player);
                if (prize != null && isNear(player, ClawRoom.SHELF, ClawRoom.REACHES) && arcade.place(prize.kind())) {
                    prize.remove();
                }
            }
            case SELL -> {
                PrizeComponent prize = PrizeComponent.heldBy(player);
                if (prize != null && isNear(player, ClawRoom.CHANGER, ClawRoom.REACHES) && arcade.sell(prize.kind())) {
                    prize.remove();
                }
            }
            case ANEW -> {
                if (here && arcade.round.state() != Round.State.PLAYING && arcade.program.phase() == Phase.IDLE) {
                    // the prizes of the last one see it and go, wherever they are
                    rounds++;
                    arcade.anew();
                }
            }
            default -> {
            }
        }
    }

    /** One tick of the levers, from who has them. */
    public void steer(ServerPlayer player, Arcade.Keys keys) {
        if (arcade != null && player.getId() == driver) {
            arcade.keys(keys);
        }
    }

    private void stepsBack(int player) {
        line.remove((Integer) player);
        if (driver == player) {
            driver = -1;
        }
    }

    /** The prizes of this round that lie or are carried about here. */
    public List<PrizeComponent> prizes() {
        List<PrizeComponent> found = new ArrayList<>();
        Vec3 at = place().origin();
        for (StudioEntity each : level().getEntities(ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(NEAR), e -> true)) {
            PrizeComponent prize = ESEntityRuntime.find(each, PrizeComponent.class);
            if (prize != null && prize.isOf(hostEntity()) && prize.round() == rounds) {
                found.add(prize);
            }
        }
        return found;
    }

    private List<ToyKind> loose() {
        return prizes().stream().map(PrizeComponent::kind).toList();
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
        ServerLevel level = (ServerLevel) level();
        ticks++;
        follow(level);
        if (nearest > SEEN * SEEN) {
            return;
        }
        if (arcade == null) {
            arcade = new Arcade(new Tuning(), level.getRandom().nextLong());
            arcade.round.load(round.coins(), round.tries(), round.wins(), round.shelf(), round.best(), round.state());
        }
        turns();
        if (ticks % 10 == 0) {
            arcade.loosePrizes(loose());
        }
        arcade.tick(nearestGuest < NEAR * NEAR);
        List<ToyKind> won = arcade.takePrizes();
        if (!won.isEmpty()) {
            won.forEach(kind -> comesOut(level, kind));
            arcade.loosePrizes(loose());
        }
        tell(level);
        show();
    }

    /** Who is here. */
    private void follow(ServerLevel level) {
        Entity host = hostEntity();
        nearest = Double.MAX_VALUE;
        nearestGuest = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            double far = player.distanceToSqr(host);
            nearest = Math.min(nearest, far);
            if (!player.isSpectator()) {
                nearestGuest = Math.min(nearestGuest, far);
            }
            wears(player, far < GUESTS * GUESTS * (guests.contains(player.getUUID()) ? 1.3 : 1));
        }
        watchers.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        guests.removeIf(id -> level.getPlayerByUUID(id) == null);
        line.removeIf(id -> !mayStand(id));
        if (driver >= 0 && !mayStand(driver)) {
            driver = -1;
        }
    }

    private boolean mayStand(int id) {
        return level().getEntity(id) instanceof Player player && player.isAlive() && !player.isSpectator()
                && isNear(player, ClawRoom.DESK, ClawRoom.AT_DESK + 1f);
    }

    /** Puts the round's coins on a guest's screen, or takes them off. */
    private void wears(ServerPlayer player, boolean on) {
        if (on) {
            guests.add(player.getUUID());
            // not only as they come: another arcade near by takes them off as its guest leaves
            if (IESEntity.of(player).esMount(WORN) == null) {
                IESEntity.of(player).addESMount(new ESMount(WORN, ClawRoom.GUEST, ESMountFlags.ADDITIVE));
            }
        } else if (guests.remove(player.getUUID())) {
            takesOff(player);
        }
    }

    /** One comes back to the world with what one wore as one left it, and the arcade may be gone. */
    static void takesOff(Player player) {
        IESEntity.of(player).removeESMount(WORN);
    }

    /** The levers go round: after each try to the next in the line. */
    private void turns() {
        Phase phase = arcade.program.phase();
        boolean over = phase == Phase.IDLE && lastPhase != Phase.IDLE;
        lastPhase = phase;
        idles = phase == Phase.IDLE && !over ? idles + 1 : 0;
        if (driver >= 0 && !line.isEmpty() && (over || idles > IDLES)) {
            line.add(driver);
            driver = -1;
        }
        if (driver < 0 && !line.isEmpty() && phase == Phase.IDLE) {
            driver = line.removeFirst();
            idles = 0;
            arcade.newDriver();
        }
    }

    /** What was won slides out of the flap. */
    private void comesOut(ServerLevel level, ToyKind kind) {
        Place place = place();
        float yaw = (level.getRandom().nextFloat() - 0.5f) * 2.5f;
        Vector3f way = new Vector3f((level.getRandom().nextFloat() - 0.5f) * 0.8f, 1.2f, 2.2f);
        StudioEntities.spawn(level, ClawRoom.prize(kind), place.world(new Vector3f(ClawRoom.CHUTE).add(0f, 0f, 0.25f)),
                place.facing(yaw), StudioEntities.Options.DEFAULT.withSaved(true), tree -> {
                    PrizeComponent prize = tree.root().getComponentInChildren(PrizeComponent.class);
                    if (prize != null) {
                        prize.wonAt(hostEntity(), rounds);
                        prize.flies(place.turned().transform(way));
                    }
                });
    }

    /**
     * Sends what moved to all who watch. What sleeps is not sent, and a machine that sleeps sends nothing. Nor is who is far
     * off sent anything: their client keeps the picture it has, so all of it is sent as they come back.
     */
    private void tell(ServerLevel level) {
        Frame frame = arcade.frame(false);
        byte[] bytes = frame.isEmpty() ? null : frame.write();
        if (bytes != null) {
            sent += bytes.length;
        }
        for (Map.Entry<UUID, Boolean> watcher : watchers.entrySet()) {
            ServerPlayer player = (ServerPlayer) level.getPlayerByUUID(watcher.getKey());
            boolean sees = player.distanceToSqr(hostEntity()) <= SEEN * SEEN;
            if (sees && !watcher.getValue()) {
                send(player, arcade.frame(true).write());
            } else if (sees && bytes != null) {
                send(player, bytes);
            }
            watcher.setValue(sees);
        }
    }

    private void send(ServerPlayer player, byte[] bytes) {
        PacketDistributor.sendToPlayer(player, new ClawMessages.Moves(hostEntity().getId(), bytes));
    }

    /** Brings the state up to what the machine is. */
    private void show() {
        String before = state();
        Round now = arcade.round;
        round.load(now.coins(), now.tries(), now.wins(), now.shelf(), now.best(), now.state());
        mood = arcade.clutch.mood();
        lookAt = arcade.clutch.lookAt();
        happening = arcade.happening();
        tilt = Math.round(arcade.tilt() * 100);
        cheers = arcade.cheer.isOn() ? arcade.cheer.began() : -1;
        resolve = arcade.resolve();
        spirit = arcade.cheer.isOn() ? Math.round(arcade.cheer.spirit() * 100) : 0;
        if (!state().equals(before) || !shownState.equals(before)) {
            markStateDirty();
        }
        shownState = state();
    }

    private transient String shownState = "";

    private String state() {
        return save(round) + driver + "," + line + mood + lookAt + happening + tilt + "," + cheers + "," + spirit + "," + resolve;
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
        if (level() instanceof ServerLevel level) {
            for (ServerPlayer player : level.players()) {
                wears(player, false);
            }
            if (hostEntity() != null && EntityLifecycle.reasonFor(hostEntity()) == EndPlayReason.DESTROYED) {
                prizesGo(level);
            }
        }
        if (arcade != null) {
            arcade.close();
            arcade = null;
        }
        if (view != null) {
            view.close();
            view = null;
        }
    }

    /** Taken away for good, the arcade leaves nothing behind, however far somebody has carried it. */
    private void prizesGo(ServerLevel level) {
        for (StudioEntity each : level.getEntities(ESEntities.STUDIO_ENTITY.get(), e -> true)) {
            PrizeComponent prize = ESEntityRuntime.find(each, PrizeComponent.class);
            if (prize != null && prize.isOf(hostEntity())) {
                prize.remove();
            }
        }
    }
}
