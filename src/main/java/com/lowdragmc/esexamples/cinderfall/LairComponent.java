package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.MoverTags;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where a body lives and how far it defends it: its home is where it first stood in the world, the way it first faced,
 * kept with it in the save, and where it is put when it is carried off; its ground is a circle about {@link #centre}. It
 * says who on that ground to fight ({@link #choose}) and whether they are the first ever to come there
 * ({@link #entrance}); what the body does about them, and going home, are its State Tree's ({@link DragonBrain}).
 */
public class LairComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":lair";

    /** How much nearer another has to be than the one it fights before it turns to them, blocks. */
    private static final float STAYS_WITH = 5f;
    /** How much nearer somebody who has just hurt it counts as, blocks, and for how long, ticks. */
    private static final float HURT_COUNTS = 8f;

    private static final int HURT_FOR = 100;

    /** Further from it than this, or higher or lower, nothing it does on its feet reaches them, blocks: its breath's. */
    private static final float REACH = 24f;

    private static final float REACH_UP = 6f;
    /** How long it goes on after somebody it cannot reach, ticks of those it is on its feet. */
    private static final int GIVES_UP_AFTER = 300;

    /** It is asked at least this often while its brain runs, ticks. */
    private static final int ASKED_WITHIN = 5;

    /** So much further than its ground it does not go by itself: it was put there. Blocks. */
    private static final float STRAYS = 16f;

    /** Its home so much over the middle of its ground, there is no walking up there. Blocks. */
    private static final float UP_ON_SOMETHING = 4f;

    @Configurable(name = "es_examples_cinderfall.lair.centre", tips = "es_examples_cinderfall.lair.centre.tips")
    @ConfigNumber(range = {-512, 512}, wheel = 0.5)
    private final Vector3f centre = new Vector3f();

    @Configurable(name = "es_examples_cinderfall.lair.wake_radius",
            tips = "es_examples_cinderfall.lair.wake_radius.tips")
    @ConfigNumber(range = {0, 256}, wheel = 1)
    private float wakeRadius = 16f;

    @Configurable(name = "es_examples_cinderfall.lair.leash_radius",
            tips = "es_examples_cinderfall.lair.leash_radius.tips")
    @ConfigNumber(range = {0, 256}, wheel = 1)
    private float leashRadius = 40f;

    @Configurable(name = "es_examples_cinderfall.lair.roam_radius",
            tips = "es_examples_cinderfall.lair.roam_radius.tips")
    @ConfigNumber(range = {0, 256}, wheel = 1)
    private float roamRadius = 40f;

    @Configurable(name = "es_examples_cinderfall.lair.height", tips = "es_examples_cinderfall.lair.height.tips")
    @ConfigNumber(range = {0, 256}, wheel = 1)
    private float height = 24f;

    /** Empty for none. */
    @Configurable(name = "es_examples_cinderfall.lair.entrance", tips = "es_examples_cinderfall.lair.entrance.tips")
    @ESAssetRef(ESAssetKinds.SEQUENCE_ID)
    private AssetRef entrance = AssetRef.EMPTY;

    private transient boolean entered;
    /** Whether it was up in the air as it was saved: a mover comes back in the mode it starts in, which is not flight. */
    private transient boolean savedAloft;

    /** Null until it has stood somewhere. */
    @Nullable
    private transient Vec3 home;

    private transient float homeYaw;
    /** The dimension its home is in, by id. */
    private transient String homeIn = "";

    @Nullable
    private transient LivingEntity target;
    /** How long {@link #target} has been out of its reach, ticks on its feet: in the air it is over them now and then. */
    private transient int unreached;
    /** The first tick it was asked whom to fight, and the last. */
    private transient int firstAsked = -1;

    private transient int asked;
    /** Whom it gave up on, each until they are within its reach again. */
    private final transient Set<UUID> givenUp = new HashSet<>();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(LairComponent.class)
                // told as well: a client hears the music of its ground ({@link BattleMusicComponent})
                .custom("home", ESStateField.SAVE | ESStateField.NET, LairComponent::writeHome, LairComponent::readHome)
                .bool("entered", ESStateField.SAVE, lair -> lair.entered, (lair, entered) -> lair.entered = entered)
                .bool("aloft", ESStateField.SAVE, LairComponent::isAloft, (lair, aloft) -> lair.savedAloft = aloft);
    }

    private boolean isAloft() {
        return hostEntity() instanceof LivingEntity body && DragonLeaps.isAloft(body);
    }

    /** One saved up in the air: on its wings first, then its brain again, which began before this was read back. */
    @Override
    public void updateTick(float deltaSeconds) {
        if (!savedAloft) {
            return;
        }
        MovementComponent mover = ESEntityRuntime.find(hostEntity(), MovementComponent.class);
        if (mover != null && !mover.hasGameplayTag(MoverTags.IS_FLYING, true)) {
            mover.queueNextMode(MovementModes.FLYING);
            return;
        }
        savedAloft = false;
        StateTreeComponent brain = ESEntityRuntime.find(hostEntity(), StateTreeComponent.class);
        if (brain != null && brain.isRunning()) {
            brain.restartLogic();
        }
    }

    private void writeHome(ESStateOut out) {
        out.bool(home != null);
        if (home != null) {
            out.f64(home.x);
            out.f64(home.y);
            out.f64(home.z);
            out.f32(homeYaw);
            out.utf(homeIn);
        }
    }

    private void readHome(ESStateIn in) {
        home = in.bool() ? new Vec3(in.f64(), in.f64(), in.f64()) : null;
        homeYaw = home == null ? 0f : in.f32();
        homeIn = home == null ? "" : in.utf();
    }

    @Override
    public void onDisable() {
        target = null;
        givenUp.clear();
        // dead or taken away: the ground is as it was before it
        if (court != null && hostEntity() != null && !hostEntity().level().isClientSide()) {
            court.restore();
        }
        court = null;
    }

    // ---- what the ground itself does

    /** The ground is looked for so far round its middle, blocks, and no more often than this, ticks. */
    private static final double COURT_WITHIN = 4;

    private static final int COURT_ASKED_EVERY = 20;

    @Nullable
    private transient CourtComponent court;

    private transient int courtAsked = -COURT_ASKED_EVERY;

    /**
     * What the arena its ground is on does in its fights ({@link CourtComponent}), on the server; null on a ground of no
     * such kind. The arena is an entity of its own, standing in the middle of the ground.
     */
    @Nullable
    public CourtComponent court() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide()) {
            return null;
        }
        if (court != null && !court.isActive()) {
            court = null;
        }
        if (court == null && host.tickCount - courtAsked >= COURT_ASKED_EVERY) {
            courtAsked = host.tickCount;
            for (Entity arena : host.level().getEntities(host, AABB.ofSize(centre(), 2 * COURT_WITHIN, 2 * COURT_WITHIN,
                    2 * COURT_WITHIN))) {
                CourtComponent found = ESEntityRuntime.find(arena, CourtComponent.class);
                if (found != null) {
                    court = found;
                    break;
                }
            }
        }
        return court;
    }

    /**
     * Where it lives: where it stands now, when it lives nowhere yet, or somewhere it has been carried off from — another
     * dimension, or further than it strays by itself. A saved one is read back a tick after its tree starts, so what
     * this says on a body's first tick may not hold on its second. On a client it is what the server says, and zero until
     * it has ({@link #isSettled}).
     */
    public Vec3 home() {
        Entity host = hostEntity();
        if (host != null && !host.level().isClientSide() && (home == null || !homeIn.equals(dimension(host))
                || !holds(host, leashRadius + STRAYS, height + STRAYS))) {
            settle(host.position(), host.getYRot());
        }
        return home == null ? Vec3.ZERO : home;
    }

    /** Whether it lives anywhere yet, as far as is known here. */
    public boolean isSettled() {
        return home != null;
    }

    private static String dimension(Entity body) {
        return body.level().dimension().location().toString();
    }

    /** The way it faces at home, degrees. */
    public float homeYaw() {
        home();
        return homeYaw;
    }

    private void settle(Vec3 place, float yaw) {
        home = place;
        homeYaw = yaw;
        homeIn = dimension(hostEntity());
        markStateDirty();
    }

    /** The middle of the ground about its home, in the level. */
    public Vec3 centre() {
        home();
        return middle();
    }

    private Vec3 middle() {
        if (home == null) {
            return Vec3.ZERO;
        }
        // the centre is in its home's own space, its front −Z
        double yaw = Math.toRadians(homeYaw);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        return home.add(-centre.x * cos + centre.z * sin, centre.y, -centre.x * sin - centre.z * cos);
    }

    public void setWakeRadius(float wakeRadius) {
        this.wakeRadius = Math.max(0f, wakeRadius);
    }

    public float leashRadius() {
        return leashRadius;
    }

    public void setLeashRadius(float leashRadius) {
        this.leashRadius = Math.max(0f, leashRadius);
    }

    /** How far over and under the middle of it its ground reaches. */
    public float height() {
        return height;
    }

    public void setHeight(float height) {
        this.height = Math.max(0f, height);
    }

    public void setCentre(Vector3f centre) {
        this.centre.set(centre);
    }

    /** How far from the middle its leaps come down, and its rounds go, on foot and in the air. */
    public float roamRadius() {
        return roamRadius;
    }

    public void setRoamRadius(float roamRadius) {
        this.roamRadius = Math.max(0f, roamRadius);
    }

    /** Whether its home is up over its ground, to be left and come back to through the air. */
    public boolean isHomeUp() {
        home();
        return home != null && home.y - middle().y > UP_ON_SOMETHING;
    }

    /** The sequence of its entrance, while it has one it has not made; empty after. */
    public String entrance() {
        return entered ? "" : entrance.ref();
    }

    public void setEntrance(String sequence) {
        entrance = AssetRef.of(sequence);
    }

    /** It makes its entrance now: there is no second. */
    public void enter() {
        entered = true;
        markStateDirty();
    }

    /** Whether {@code body} is so near the middle of the ground, along it and over or under it. */
    private boolean holds(Entity body, float radius, float height) {
        Vec3 middle = middle();
        double x = body.getX() - middle.x;
        double z = body.getZ() - middle.z;
        return x * x + z * z <= radius * radius && Math.abs(body.getY() - middle.y) <= height;
    }

    /** Every player on its ground, as far as its leash reaches, whether it would fight them or not. On the server. */
    public List<ServerPlayer> visitors() {
        home();
        return hostEntity() != null && hostEntity().level() instanceof ServerLevel level
                ? level.getPlayers(player -> holds(player, leashRadius, height))
                : List.of();
    }

    /** {@code point}, or the nearest to it that is {@code margin} inside where it roams, along the ground. */
    public Vec3 within(Vec3 point, float margin) {
        home();
        Vec3 middle = middle();
        Vec3 off = point.subtract(middle).multiply(1, 0, 1);
        double most = Math.max(0f, roamRadius - margin);
        double far = off.length();
        return far <= most ? point : new Vec3(
                middle.x + off.x * most / far, point.y, middle.z + off.z * most / far);
    }

    /**
     * Who it fights now, on the server: a player it can hurt within its wake radius — its leash radius once it is
     * {@code awake} — or whoever hurt it last within its leash. The nearest, but it stays with the one it fights until
     * another is a good deal nearer, and somebody who has just hurt it counts as nearer than they are. Somebody it has
     * not been able to reach for a while it gives up on, until it could. Nobody on its first tick.
     */
    @Nullable
    public LivingEntity choose(boolean awake) {
        if (!(hostEntity() instanceof LivingEntity self) || self.level().isClientSide()) {
            return null;
        }
        if (firstAsked < 0) {
            firstAsked = self.tickCount;
        }
        if (self.tickCount == firstAsked) {
            // a saved one does not know its home yet, nor that it has made its entrance
            return null;
        }
        home();
        LivingEntity hurtBy = self.getLastHurtByMob();
        boolean recently = hurtBy != null && self.tickCount - self.getLastHurtByMobTimestamp() <= HURT_FOR;
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        for (Player player : self.level().players()) {
            boolean follows = awake || recently && player == hurtBy;
            if (!fights(self, player) || !holds(player, follows ? leashRadius : wakeRadius, height)) {
                continue;
            }
            double far = distance(self, player, recently ? hurtBy : null);
            if (far < least) {
                least = far;
                best = player;
            }
        }
        if (recently && !(hurtBy instanceof Player) && fights(self, hurtBy) && holds(hurtBy, leashRadius, height)
                && distance(self, hurtBy, hurtBy) < least) {
            best = hurtBy;
        }
        // while its brain is held it is not asked, and nobody gets away from it
        int since = Math.min(self.tickCount - asked, ASKED_WITHIN);
        asked = self.tickCount;
        if (best != target) {
            unreached = 0;
        } else if (best != null && !flies(self)) {
            unreached = reaches(self, best) ? 0 : unreached + since;
            if (unreached > GIVES_UP_AFTER) {
                givenUp.add(best.getUUID());
                best = null;
            }
        }
        target = best;
        return best;
    }

    /** Whom {@link #choose} said last. */
    @Nullable
    public LivingEntity target() {
        return target;
    }

    private static boolean flies(LivingEntity self) {
        CharacterMovementComponent mover = ESEntityRuntime.find(self, CharacterMovementComponent.class);
        return mover != null && mover.isFlying();
    }

    private static boolean reaches(LivingEntity self, LivingEntity other) {
        double x = other.getX() - self.getX();
        double z = other.getZ() - self.getZ();
        return x * x + z * z <= REACH * REACH && Math.abs(other.getY() - self.getY()) <= REACH_UP;
    }

    private double distance(LivingEntity self, LivingEntity other, @Nullable LivingEntity hurtBy) {
        double far = self.distanceTo(other);
        if (other == target) {
            far -= STAYS_WITH;
        }
        return other == hurtBy ? far - HURT_COUNTS : far;
    }

    private boolean fights(LivingEntity self, @Nullable LivingEntity other) {
        if (other == null
                || other == self
                || !other.isAlive()
                || other.level() != self.level()
                || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(other)) {
            return false;
        }
        // flying home past them is no reason to turn back
        if (reaches(self, other) && !flies(self)) {
            givenUp.remove(other.getUUID());
        }
        return !givenUp.contains(other.getUUID());
    }
}
