package com.lowdragmc.esexamples.ai_playground.claw;

import com.lowdragmc.entitystudio.core.collision.CollisionEnabled;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Action;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A toy that was won: a body of the level that lies about, is carried in somebody's arms, is thrown and caught. The server
 * moves its trunk; how the rest of it dangles each client works out for itself.
 */
public final class PrizeComponent extends ESComponent {

    public static final String TYPE = ClawExample.NS + ":prize";

    /** What shows the prize on a client. */
    public interface View {
        void tick();

        void frame(float seconds);

        void close();
    }

    /** Makes the views; set by the client. */
    @Nullable
    public static Function<PrizeComponent, View> views;

    private static final double REACHES = 4.5;
    private static final float THROWS = 9f;
    /** For so long after a throw somebody with empty arms catches it, this near to their chest. */
    private static final int CATCHES = 50;
    private static final double CAUGHT = 0.95;

    /** The kind of toy, by its name in the table. */
    @Configurable(name = "es_examples_claw.prize.kind", tips = "es_examples_claw.prize.kind.tips")
    public String kind = "owl";

    private int holder = -1;
    private int hugs;
    /** The arcade it was won in, and in which of its rounds; null for one that was put into the level by itself. */
    @Nullable
    private UUID home;
    private int round;

    @Nullable
    private transient View view;
    private transient int thrower = -1;
    private transient int thrownFor;
    @Nullable
    private transient Vector3f flies;
    private transient boolean carried;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(PrizeComponent.class)
                .varInt("holder", ESStateField.NET, p -> p.holder, (p, v) -> p.holder = v)
                .varInt("hugs", ESStateField.NET, p -> p.hugs, (p, v) -> p.hugs = v)
                .utf("home", ESStateField.NET | ESStateField.SAVE, p -> p.home == null ? "" : p.home.toString(),
                        (p, v) -> p.home = v.isEmpty() ? null : UUID.fromString(v))
                .varInt("round", ESStateField.NET | ESStateField.SAVE, p -> p.round, (p, v) -> p.round = v)
                // who had it is not there when it is loaded, and its body, still in their arms, was saved asleep: it is let go
                .bool("carried", ESStateField.SAVE, p -> p.holder >= 0, (p, v) -> p.flies = v ? new Vector3f() : p.flies);
    }

    public ToyKind kind() {
        return ToyTable.kind(kind);
    }

    /** Who carries it, by entity, or -1. */
    public int holder() {
        return holder;
    }

    public int hugs() {
        return hugs;
    }

    /** Which of its arcade's rounds it was won in. */
    public int round() {
        return round;
    }

    /** Whether it was won in that arcade. */
    public boolean isOf(Entity arcade) {
        return arcade.getUUID().equals(home);
    }

    @Nullable
    public View view() {
        return view;
    }

    /** Where the trunk of what {@code player} carries is, before their chest. */
    public static Vec3 chest(Player player, Vec3 feet, float yawDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        double high = player.getEyeHeight() - 0.48;
        return feet.add(-Math.sin(yaw) * 0.42, high, Math.cos(yaw) * 0.42);
    }

    // ---- on the server

    /** What {@code player} has in their arms, or null. */
    @Nullable
    public static PrizeComponent heldBy(Player player) {
        for (StudioEntity each : player.level().getEntities(ESEntities.STUDIO_ENTITY.get(), player.getBoundingBox().inflate(4), e -> true)) {
            PrizeComponent prize = ESEntityRuntime.find(each, PrizeComponent.class);
            if (prize != null && prize.holder == player.getId()) {
                return prize;
            }
        }
        return null;
    }

    void wonAt(Entity arcade, int round) {
        home = arcade.getUUID();
        this.round = round;
    }

    /** It is put into the level with this speed, blocks a second. */
    void flies(Vector3f speed) {
        flies = speed;
    }

    /** Does what {@code player} asks for with this toy, if they may. */
    public void act(ServerPlayer player, Action action) {
        Entity host = hostEntity();
        if (host == null || player.isSpectator() || player.distanceToSqr(host) > REACHES * REACHES) {
            return;
        }
        boolean mine = holder == player.getId();
        switch (action) {
            case TAKE -> {
                if (holder < 0 && heldBy(player) == null) {
                    held(player);
                    sound("squeak", 1f);
                }
            }
            case THROW -> {
                if (mine) {
                    thrower = player.getId();
                    thrownFor = 0;
                    Vec3 look = player.getLookAngle();
                    letGo(player.getEyePosition().add(look.scale(0.6)).add(0, -0.15, 0),
                            look.scale(THROWS).add(0, 1.6, 0).add(player.getDeltaMovement().scale(10)).toVector3f());
                    sound("throw", 1f);
                }
            }
            case PUT_DOWN -> {
                if (mine) {
                    letGo(host.position(), new Vector3f());
                }
            }
            case HUG -> {
                if (mine) {
                    hugs++;
                    markStateDirty();
                    sound("squeak", 1.15f);
                }
            }
            default -> {
            }
        }
    }

    private void held(Player player) {
        holder = player.getId();
        thrower = -1;
        IESEntity.of(player).addESMount(new ESMount(ClawRoom.ARMS_MOUNT, ClawRoom.ARMS, ESMountFlags.ADDITIVE));
        markStateDirty();
    }

    private void letGo(Vec3 at, Vector3f speed) {
        armsFree();
        holder = -1;
        hostEntity().setPos(at);
        flies = speed;
        markStateDirty();
    }

    public void remove() {
        armsFree();
        hostEntity().discard();
    }

    private void armsFree() {
        if (holder >= 0 && level().getEntity(holder) instanceof Player player) {
            takesOff(player);
        }
    }

    /** One comes back to the world with what one wore as one left it. */
    static void takesOff(Player player) {
        IESEntity.of(player).removeESMount(ClawRoom.ARMS_MOUNT);
    }

    private void sound(String name, float pitch) {
        Vec3 at = hostEntity().position();
        level().playSound(null, at.x, at.y, at.z, ClawSounds.of(name), SoundSource.PLAYERS, 0.8f, pitch);
    }

    // ---- every tick

    @Override
    public void updateTick(float deltaSeconds) {
        if (level() == null || isEditorTree()) {
            return;
        }
        carry();
        if (level().isClientSide()) {
            if (view == null && views != null) {
                view = views.apply(this);
            }
            if (view != null) {
                view.tick();
            }
            return;
        }
        if (thrower >= 0) {
            fliesOn((ServerLevel) level());
        }
        if (isOver((ServerLevel) level())) {
            remove();
        }
    }

    /** Whether another round has begun in its arcade. One that is loaded after its prize still counts from 0 for a tick. */
    private boolean isOver(ServerLevel level) {
        Entity host = home == null ? null : level.getEntity(home);
        ClawComponent arcade = host == null ? null : ESEntityRuntime.find(host, ClawComponent.class);
        return arcade != null && round < arcade.rounds();
    }

    /** While it is carried it is no body others bump into; the server takes it along. */
    private void carry() {
        Entity host = hostEntity();
        RigidBodyComponent body = owner().root().getComponent(RigidBodyComponent.class);
        boolean now = holder >= 0;
        if (now != carried) {
            carried = now;
            for (ColliderComponent collider : owner().root().getComponentsInChildren(ColliderComponent.class, new ArrayList<>())) {
                collider.setCollisionEnabled(now ? CollisionEnabled.NO_COLLISION : CollisionEnabled.QUERY_AND_PHYSICS);
            }
            if (!level().isClientSide()) {
                body.setSimulatePhysics(!now);
            }
        }
        if (level().isClientSide()) {
            return;
        }
        if (now) {
            if (level().getEntity(holder) instanceof Player player && player.isAlive() && !player.isSpectator()) {
                host.setPos(chest(player, player.position(), player.getYRot()));
                host.setYRot(player.getYRot());
            } else {
                letGo(host.position(), new Vector3f());
            }
        } else if (flies != null && body.currentBody() != null) {
            body.setPhysicsLinearVelocity(flies, false);
            body.setPhysicsAngularVelocityInDegrees(new Vector3f(flies.z * 20f, 0f, -flies.x * 20f), false);
            body.wakeRigidBody();
            flies = null;
        }
    }

    /** Whoever it flies at and has their arms free, has it. */
    private void fliesOn(ServerLevel level) {
        if (++thrownFor > CATCHES || holder >= 0) {
            thrower = -1;
            return;
        }
        Vec3 at = hostEntity().position();
        for (ServerPlayer player : level.players()) {
            if (player.getId() != thrower && !player.isSpectator() && player.isAlive()
                    && at.distanceTo(player.position().add(0, player.getEyeHeight() - 0.4, 0)) < CAUGHT && heldBy(player) == null) {
                held(player);
                sound("catch", 1f);
                return;
            }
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
        if (view != null) {
            view.close();
            view = null;
        } else if (level() != null && !level().isClientSide()) {
            armsFree();
        }
    }

    /** How the trunk lies, as the client sees it. */
    public Quaternionf turned(float partialTicks) {
        return owner().root().tree().hostToWorld(new Matrix4f(), partialTicks).getNormalizedRotation(new Quaternionf());
    }
}
