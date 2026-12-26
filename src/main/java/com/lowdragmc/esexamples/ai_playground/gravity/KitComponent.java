package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgTypes;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.movement.layered.LinearVelocityMove;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.control.ControllerComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.esexamples.ai_playground.gravity.client.GravityClient;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What a player wears in the room: their health and their guns. The keys are read on their own machine, which says what
 * was shot at from where; what comes of it is the server's.
 */
public final class KitComponent extends Actor {

    public static final String TYPE = "es_examples_gravity:kit";

    public static final float HEALTH = 100f;
    /** How high over their feet a player sees from. */
    public static final float EYES = 1.62f;

    private static final String SHOOT = "shoot";
    private static final String DROP = "drop";
    private static final String TAKE = "take";
    private static final String AGAIN = "again";
    private static final String LEAVE = "leave";
    private static final String HURT = "hurt";

    /** What a shot may be early by, ticks: they do not arrive as evenly as they were made. */
    private static final int LENIENCE = 2;
    /** How far from where the server has their eyes a shot may start, blocks. While the room turns that is much. */
    private static final double ASTRAY = 4;
    /** How far a shot may miss, by the server's reckoning, what the player saw it hit. */
    private static final float BEHIND = 1.2f;

    /** The guns as their player sees them, one child for each {@link Weapon} by its name in small letters. */
    @Configurable(name = "es_examples_gravity.kit.view", tips = "es_examples_gravity.kit.view.tips")
    public ESObjectRef view = new ESObjectRef();

    /** The same in the hand of the player everybody else sees. */
    @Configurable(name = "es_examples_gravity.kit.held", tips = "es_examples_gravity.kit.held.tips")
    public ESObjectRef held = new ESObjectRef();

    private int arenaId = -1;
    private float health = HEALTH;
    private boolean up = true;
    private Weapon weapon = Weapon.PULSE;
    private int holding = -1;

    /** Server: which side the player's own gravity was last told. */
    @Nullable
    private transient Side pulledTo;

    private final transient long[] readyAt = new long[Weapon.values().length];

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(KitComponent.class)
                .varInt("arena", ESStateField.NET, k -> k.arenaId, (k, v) -> k.arenaId = v)
                .f32("health", ESStateField.NET, k -> k.health, (k, v) -> k.health = v)
                .bool("up", ESStateField.NET, k -> k.up, (k, v) -> k.up = v)
                .varInt("weapon", ESStateField.NET, k -> k.weapon.ordinal(), (k, v) -> k.weapon = Weapon.at(v))
                .varInt("holding", ESStateField.NET, k -> k.holding, (k, v) -> k.holding = v);
    }

    @Override
    protected void defineRpcs(ESRpcSchema.Builder<ESComponent> builder) {
        super.defineRpcs(builder);
        builder.as(KitComponent.class)
                .server(
                        SHOOT,
                        RpcArgs.of(RpcArgTypes.INT, RpcArgTypes.VEC3D, RpcArgTypes.VEC3, RpcArgTypes.INT),
                        (self, args, call) -> self.shoot(
                                Weapon.at((int) args[0]), (Vector3d) args[1], (Vector3f) args[2], (int) args[3]))
                .server(DROP, RpcArgs.of(), (self, args, call) -> self.letGo(null))
                .server(TAKE, RpcArgs.of(RpcArgTypes.INT), (self, args, call) -> self.take(Weapon.at((int) args[0])))
                .server(AGAIN, RpcArgs.of(), (self, args, call) -> self.again())
                .server(LEAVE, RpcArgs.of(), (self, args, call) -> self.goAway())
                .client(HURT, RpcArgs.of(RpcArgTypes.VEC3D, RpcArgTypes.FLOAT), (self, args, call) -> {
                    if (self.level().isClientSide()) {
                        GravityClient.hurt(self, (Vector3d) args[0], (float) args[1]);
                    }
                });
    }

    @Override
    protected void play() {
        Round round = round();
        if (round != null && !round.isInside(player())) {
            // asked here as well: a room nobody is near does not tick, and would keep them for ever
            round.leave(player());
            return;
        }
        carry();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (onServer()) {
            letGo(null);
        }
    }

    // ---- on the player's own machine ----

    /** Client. {@code target} is the entity the shot was seen to hit, or null. */
    public void askToShoot(Weapon weapon, Vector3d from, Vector3f way, @Nullable Entity target) {
        rpc(SHOOT, weapon.ordinal(), from, way, target == null ? -1 : target.getId());
    }

    public void askToDrop() {
        rpc(DROP);
    }

    public void askToTake(Weapon weapon) {
        rpc(TAKE, weapon.ordinal());
    }

    public void askForAnother() {
        rpc(AGAIN);
    }

    public void askToLeave() {
        rpc(LEAVE);
    }

    // ---- on the server ----

    @Nullable
    private Round round() {
        ArenaComponent arena = arena();
        return arena == null ? null : arena.roundOrNull();
    }

    private ServerPlayer player() {
        return (ServerPlayer) hostEntity();
    }

    /** Whether it was not in {@code arena} yet. */
    boolean join(ArenaComponent arena) {
        int id = arena.hostEntity().getId();
        if (arenaId == id) {
            return false;
        }
        arenaId = id;
        markStateDirty();
        return true;
    }

    @Nullable
    Side pulledTo() {
        return pulledTo;
    }

    void pulledTo(Side side) {
        pulledTo = side;
    }

    private void take(Weapon weapon) {
        if (this.weapon != weapon) {
            letGo(null);
            this.weapon = weapon;
            markStateDirty();
        }
    }

    private void again() {
        Round round = round();
        if (round != null && round.match().phase().isOver()) {
            round.startOver();
        }
    }

    private void goAway() {
        Round round = round();
        if (round != null) {
            round.leave(player());
        }
    }

    /** The shot is where the player says, for they aim by what they see; what they say is held to what could be. */
    private void shoot(Weapon with, Vector3d from, Vector3f way, int targetId) {
        Round round = round();
        if (round == null || !up || !from.isFinite() || !way.isFinite() || way.lengthSquared() < 0.5f) {
            return;
        }
        long now = level().getGameTime();
        if (now + LENIENCE < readyAt[with.ordinal()]) {
            return;
        }
        readyAt[with.ordinal()] = Math.max(now, readyAt[with.ordinal()]) + with.interval();
        take(with);
        way.normalize();
        Vector3d eyes = Mark.over(player(), EYES);
        if (from.distance(eyes) > ASTRAY || !Room.contains(round.arena().toRoom(from), 0)) {
            from = eyes;
        }
        switch (with) {
            case PULSE -> pulse(round, from, way, targetId);
            case ORB -> throwOrb(round, from, way);
            case TETHER -> tether(round, from, way, targetId);
        }
    }

    private void pulse(Round round, Vector3d from, Vector3f way, int targetId) {
        ArenaComponent arena = round.arena();
        Mark.Hit hit = Mark.trace(arena, from, way, Weapon.PULSE_RANGE, Weapon.PULSE_RADIUS, mark -> true);
        hit = seen(arena, from, way, targetId, Weapon.PULSE_RANGE, hit);
        arena.cue(Cue.PULSE, from, hit.at(), player(), 0f);
        if (hit.mark() instanceof FoeComponent foe) {
            foe.hurt(Weapon.PULSE.damage(), Harm.Cause.SHOT, player());
        } else if (hit.mark() instanceof LooseComponent loose) {
            loose.shot(way, player());
        } else {
            Room.Panel panel = Room.panelAt(arena.toRoom(hit.at()));
            if (panel != null) {
                round.turn(panel.side(), player(), hit.at());
            }
        }
    }

    /** What the player saw their shot hit, where that is near enough to what it meets here; else {@code hit}. */
    private Mark.Hit seen(ArenaComponent arena, Vector3d from, Vector3f way, int targetId, double range, Mark.Hit hit) {
        Entity target = targetId < 0 ? null : level().getEntity(targetId);
        Mark mark = target == null || hit.mark() != null && hit.mark().hostEntity() == target
                ? null
                : ESEntityRuntime.find(target, Mark.class);
        if (mark == null || !mark.isThere()) {
            return hit;
        }
        double at = Reach.along(from, way, range, mark.feet(), mark.head(), mark.radius() + BEHIND);
        boolean inView = at < Room.trace(arena.toRoom(from), way, range) + BEHIND;
        return inView ? new Mark.Hit(mark, at, new Vector3d(way).mul(at).add(from)) : hit;
    }

    private void throwOrb(Round round, Vector3d from, Vector3f way) {
        double clear = Math.max(0, Room.trace(round.arena().toRoom(from), way, 2) - 0.4);
        Vector3d at = new Vector3d(way).mul(Math.min(0.9, clear)).add(from);
        StudioEntity orb = round.spawn(GravityExample.ORB, at, root -> {
            LooseComponent loose = root.getComponentInChildren(LooseComponent.class);
            if (loose != null) {
                loose.startWith(new Vector3f(way).mul(Weapon.ORB_SPEED), player());
            }
        });
        if (orb != null) {
            round.arena().cue(Cue.ORB_THROWN, at, at, player(), 0f);
        }
    }

    /** With empty hands takes hold of what is ahead, with something in them throws it. */
    private void tether(Round round, Vector3d from, Vector3f way, int targetId) {
        if (holding >= 0) {
            LooseComponent thrown = letGo(new Vector3f(way).mul(Weapon.TETHER_THROW));
            if (thrown != null) {
                round.arena().cue(Cue.TETHER_THREW, thrown.feet(), thrown.feet(), player(), 0f);
            }
            return;
        }
        ArenaComponent arena = round.arena();
        Mark.Hit hit = Mark.trace(
                arena, from, way, Weapon.TETHER_RANGE, 0.4f, mark -> mark instanceof LooseComponent loose && loose.isTakeable());
        hit = seen(arena, from, way, targetId, Weapon.TETHER_RANGE, hit);
        if (hit.mark() instanceof LooseComponent loose && loose.isTakeable()) {
            loose.heldBy(this);
            holding = loose.hostEntity().getId();
            markStateDirty();
            arena.cue(Cue.TETHER_TOOK, from, loose.feet(), player(), 0f);
        }
    }

    private void carry() {
        if (holding < 0) {
            return;
        }
        Round round = round();
        LooseComponent loose = held();
        if (round == null || loose == null || !up) {
            letGo(null);
            return;
        }
        Vector3d eyes = Mark.over(player(), EYES);
        Vec3 look = player().getLookAngle();
        Vector3f way = new Vector3f((float) look.x, (float) look.y, (float) look.z);
        double clear = Room.trace(round.arena().toRoom(eyes), way, Weapon.TETHER_HOLD + 0.8) - 0.8;
        loose.carryTo(new Vector3d(way).mul(Math.max(0.5, clear)).add(eyes));
    }

    @Nullable
    private LooseComponent held() {
        Entity entity = holding < 0 ? null : level().getEntity(holding);
        return entity == null ? null : ESEntityRuntime.find(entity, LooseComponent.class);
    }

    /** Lets go of what is held, sent off with {@code thrown} when that is given. What it was, null with empty hands. */
    @Nullable
    private LooseComponent letGo(@Nullable Vector3f thrown) {
        if (holding < 0) {
            return null;
        }
        LooseComponent loose = held();
        holding = -1;
        markStateDirty();
        if (loose != null) {
            loose.letGo(thrown, player());
        }
        return loose;
    }

    /** Server. Takes {@code damage} from the player, dealt from {@code from}. */
    public void hurt(float damage, Vector3d from) {
        Round round = round();
        if (!up || round == null || !round.match().phase().isPlaying()) {
            return;
        }
        health = Math.max(0f, health - damage);
        up = health > 0f;
        markStateDirty();
        rpc(HURT, from, damage);
        Vector3d at = Mark.over(player(), 1);
        round.arena().cue(up ? Cue.PLAYER_HURT : Cue.PLAYER_DOWN, at, at, player(), damage);
        if (!up) {
            round.wentDown(player());
            goDown();
        }
    }

    /** Broken, until the next wave. */
    void goDown() {
        health = 0f;
        up = false;
        letGo(null);
        holdStill(true);
        markStateDirty();
    }

    /** Server. Sends them off their feet, {@code change} in blocks/s. */
    void throwUp(Vector3f change) {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        if (mover != null && up) {
            mover.queueLayeredMove(LinearVelocityMove.impulse(change.x, change.y, change.z));
        }
    }

    /** Server. Does nothing for one who is down. */
    public void heal(float amount) {
        if (up && health < HEALTH) {
            health = Math.min(HEALTH, health + amount);
            markStateDirty();
        }
    }

    /** On their feet with {@code health}, whether they were down or not. */
    void rise(float health) {
        this.health = health;
        if (!up) {
            up = true;
            holdStill(false);
        }
        markStateDirty();
    }

    private void holdStill(boolean still) {
        ControllerComponent controller = ESEntityRuntime.drivingController(hostEntity());
        if (controller != null) {
            controller.clientIgnoreMoveInput(still);
        }
    }

    // ---- both sides ----

    @Nullable
    public ArenaComponent arena() {
        Entity arena = arenaId < 0 || level() == null ? null : level().getEntity(arenaId);
        return arena == null ? null : ESEntityRuntime.find(arena, ArenaComponent.class);
    }

    public float health() {
        return health;
    }

    /** Whether they are on their feet: one who is down waits for the next wave. */
    public boolean isUp() {
        return up;
    }

    public Weapon weapon() {
        return weapon;
    }

    /** The entity in the tether, null with empty hands. */
    @Nullable
    public Entity holding() {
        return holding < 0 || level() == null ? null : level().getEntity(holding);
    }
}
