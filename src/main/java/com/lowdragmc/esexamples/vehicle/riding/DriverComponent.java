package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.ActionSource;
import com.lowdragmc.entitystudio.runtime.input.MappingContexts;
import com.lowdragmc.entitystudio.runtime.player.PlayerSkinComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.FirstPersonRender;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.esexamples.vehicle.sim.VehicleNitroSettings;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The player's half of driving, worn on the player: a key that gets into a car by the door the player stands at and out
 * of the one ridden, the prompt over that door, the hands put on the wheel of a seat that has hand targets, and the
 * dashboard shown while driving.
 *
 * <p>The prompt is put up on the wearer's own machine only, over the entry the key would get in by now
 * ({@link Seats#entryFor}, which the server asks too): another player's key may do something else, or nothing.
 *
 * <p>Where the seat has a way in and out to play ({@link SeatTransitionComponent}), the key first walks the wearer up
 * to the entry's spot, where the way in starts; a movement key of theirs, or the key again, stops the walk. Then it
 * starts the wearer's {@link SeatWayAbility}, which plays the way on their machine at once and asks the server. While
 * the wearer gets in or out the {@link #busyContext} is added (its clicks off), the prompt and the dashboard are down,
 * the hands are the montage's, the key does nothing, and a sneak gives the way up where it is.
 *
 * <p>The hands are the job of the Anim Layer Overlay beside it, whose blueprint reaches the arms to two points: this
 * writes the seat's two hand targets into that blueprint's {@link #LEFT_HAND} and {@link #RIGHT_HAND}, and
 * {@link #HANDS_ON_WHEEL} 1 while there are targets to reach. The points are written in the rig's own frame, not the
 * level's: the wheel hardly moves against the driver, so a point written after the blueprint has already run this
 * frame is still in the right place, where a level position would be a frame behind a car going fast.
 *
 * <p>While they hold the wheel the wearer sees those arms in first person too, and nothing else of their body: the
 * meshes the body's {@link PlayerSkinComponent} lists as its arms.
 *
 * <p>The dashboard is the HUD beside it: its labels {@link #SPEED}, {@link #GEAR} and {@link #RPM} and its bar
 * {@link #NITRO} written each frame, shown only while driving.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class DriverComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:driver";

    /** The overlay blueprint's variables this writes. */
    public static final String LEFT_HAND = "LeftHand";

    public static final String RIGHT_HAND = "RightHand";
    public static final String HANDS_ON_WHEEL = "HandsOnWheel";

    /** The dashboard's elements this writes, by id. */
    public static final String DASHBOARD = "dashboard";

    public static final String SPEED = "speed";
    public static final String GEAR = "gear";
    public static final String RPM = "rpm";
    /** What fills the nitro's bar, as wide as there is nitro left; its colour says whether it can burn. */
    public static final String NITRO = "nitro";
    /** The whole row it is in, there only for a car that has nitro. */
    public static final String NITRO_ROW = "nitro_row";

    public static final int NITRO_READY = 0xFF3D8BFF;
    private static final int NITRO_BURNING = 0xFFC8ECFF;
    private static final int NITRO_SPENT = 0xFF9A5A2C;

    private static final String GET_IN_OR_OUT = "get_in_or_out";

    @Configurable(name = "es_examples_vehicle.driver.action", tips = "es_examples_vehicle.driver.action.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef getInAction = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.driver.reach", tips = "es_examples_vehicle.driver.reach.tips")
    @ConfigNumber(range = {0f, 16f})
    public float reach = 4f;

    /** The input context the wearer's machine adds while they get in or out, for its clicks. */
    @Configurable(name = "es_examples_vehicle.driver.busy_context", tips = "es_examples_vehicle.driver.busy_context.tips")
    @ESAssetRef(ESAssetKinds.INPUT_CONTEXT_ID)
    private AssetRef busyContext = AssetRef.EMPTY;

    private transient boolean keyHeld;
    private transient boolean sneakHeld;
    /**
     * The body the wearer was let through on a way in or out that is over, until they are clear of it or ride it
     * ({@link #letThroughUntilClear}); on every side, as the letting through is.
     */
    @Nullable
    private transient Entity letThrough;
    /** The busy context this added, so it is taken away once, and the one added. */
    @Nullable
    private transient String busyAdded;
    /** On the wearer's client, the entry whose prompt is up. */
    @Nullable
    private transient SeatEntryComponent prompting;
    /** The dashboard last shown or hidden, and which: a template saved again builds a new one. */
    @Nullable
    private transient UIElement dashboardSet;

    private transient boolean dashboardShown;
    /** The nitro bar's colour as last set. */
    private transient int nitroShown = NITRO_READY;

    private final transient List<MeshRendererBase> arms = new ArrayList<>();
    /** Those of {@link #arms} this has their wearer see in first person, and the body they are of. */
    private final transient List<MeshRendererBase> armsSeen = new ArrayList<>();

    @Nullable
    private transient PlayerSkinComponent armsOf;

    private final transient Matrix4f rigToLevel = new Matrix4f();
    private final transient Vector3f inRig = new Vector3f();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineRpcs(ESRpcSchema.Builder<ESComponent> builder) {
        super.defineRpcs(builder);
        builder.as(DriverComponent.class)
                .server(
                        GET_IN_OR_OUT,
                        RpcArgs.of(),
                        (self, args, call) -> self.atOnce(),
                        // a player's own key, nobody else's
                        (self, args, call) -> call.sender() != null && call.sender() == self.hostEntity());
    }

    // ---- getting in and out

    /**
     * Gets out of what the wearer rides, or in: by the entry they stand at ({@link Seats#entryFor}), into the seat it
     * gives; else, into the nearest body in reach that has seats and no entry. A seat's way in and out is played where
     * it has one ({@link SeatTransitionComponent}) and the wearer has been given it ({@link SeatWayAbility}), by the
     * side that moves the wearer: a player's own client, the server for anything else. Otherwise the server seats them,
     * or takes them out, at once; a client's call asks it to.
     *
     * @return whether the wearer got in or out, is on the way, or (a client asking the server) asked
     */
    @ScriptCallable(keywords = {"enter", "exit", "vehicle", "seat"})
    public boolean getInOrOut() {
        Entity host = hostEntity();
        if (host == null || SeatWayAbility.isOnTheWay(host)) {
            return false;
        }
        if (ESEntityRuntime.isLocallyControlled(host)) {
            Boolean started = startWay(host);
            if (started != null) {
                return started;
            }
        }
        return host.level().isClientSide ? rpc(GET_IN_OR_OUT) : atOnce();
    }

    /**
     * Starts the wearer's way in or out where the seat has one to play: out of the seat they sit in, or in by the
     * entry they stand at.
     *
     * @return whether it started; null when there is no way to play, for the key to get in or out at once. A way
     *     refused (another ability blocking it, say) is not got round that way
     */
    @Nullable
    private Boolean startWay(Entity host) {
        if (host.isPassenger()) {
            SeatComponent seat = SeatLibrary.getSeat(host);
            SeatTransitionComponent way = SeatTransitionComponent.of(seat);
            if (way == null
                    || !way.canPlay(host, SeatTransitionComponent.Way.OUT)
                    || !SeatWayAbility.isGiven(host, SeatTransitionComponent.Way.OUT)) {
                return null;
            }
            return SeatWayAbility.start(host, SeatTransitionComponent.Way.OUT, host.getVehicle(), null, seat);
        }
        Seats.Entry entry = Seats.entryFor(host);
        if (!playsWayIn(host, entry)) {
            return null;
        }
        return SeatWayAbility.start(host, SeatTransitionComponent.Way.IN, entry.body(), entry.entry(), entry.seat());
    }

    /** Whether getting in by {@code entry} plays its seat's way in, for {@code host}. */
    private static boolean playsWayIn(Entity host, @Nullable Seats.Entry entry) {
        SeatTransitionComponent way = entry == null ? null : SeatTransitionComponent.of(entry.seat());
        return way != null
                && way.startsAt(entry.entry())
                && way.canPlay(host, SeatTransitionComponent.Way.IN)
                && SeatWayAbility.isGiven(host, SeatTransitionComponent.Way.IN);
    }

    /** On the server: the wearer out of what they ride, or into a seat, at once. */
    private boolean atOnce() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide || SeatWayAbility.isOnTheWay(host)) {
            return false;
        }
        if (host.isPassenger()) {
            return SeatLibrary.getOut(host);
        }
        Seats.Entry entry = Seats.entryFor(host);
        if (entry != null) {
            return SeatLibrary.getIn(host, entry.body(), entry.seat());
        }
        Entity body = nearestWithSeats(host);
        return body != null && SeatLibrary.getIn(host, body, null);
    }

    /**
     * Lets {@code rider}, at the end of a way in or out of {@code body}, through it until they are clear of it or ride
     * it, so one given up inside it walks out rather than being thrown out. Kept by the driver they wear; with none, the
     * letting through ends at once.
     */
    static void letThroughUntilClear(Entity rider, Entity body) {
        DriverComponent driver = ESEntityRuntime.find(rider, DriverComponent.class);
        if (driver != null && driver.isActive()) {
            // one body at a time: another still held (given up inside it, then off into this one) is let go
            Entity before = driver.letThrough;
            if (before != null && before != body) {
                Body.of(rider).ignoreWhenMoving(before, false);
            }
            driver.letThrough = body;
            driver.holdLetThrough(rider);
        } else {
            Body.of(rider).ignoreWhenMoving(body, false);
        }
    }

    /** Ends {@link #letThrough} once the wearer is clear of the body or rides it; not while on another way. */
    private void holdLetThrough(Entity host) {
        Entity body = letThrough;
        if (body == null || SeatWayAbility.isOnTheWay(host)) {
            return;
        }
        if (body.isRemoved() || host.getVehicle() == body || Seats.clearOf(body, host)) {
            letThrough = null;
            Body.of(host).ignoreWhenMoving(body, false);
        }
    }

    /** The busy context added while the wearer gets in or out, taken away after. */
    private void busy(boolean on) {
        String want = on && !busyContext.isEmpty() ? busyContext.ref() : null;
        if (java.util.Objects.equals(want, busyAdded)) {
            return;
        }
        if (busyAdded != null) {
            MappingContexts.remove(busyAdded);
        }
        if (want != null) {
            MappingContexts.add(want);
        }
        busyAdded = want;
    }

    /**
     * The nearest body in reach, from the eyes to its box, that has seats and no entry; null when none. A body with
     * entries is got into at one of them only.
     */
    @Nullable
    private Entity nearestWithSeats(Entity host) {
        Vec3 eyes = host.getEyePosition();
        double most = (double) reach * reach;
        return host
                .level()
                .getEntities(
                        host,
                        host.getBoundingBox().inflate(reach),
                        each -> each.getBoundingBox().distanceToSqr(eyes) <= most
                                && !Seats.of(each).isEmpty()
                                && Seats.entriesOf(each).isEmpty())
                .stream()
                .min(Comparator.comparingDouble(each -> each.getBoundingBox().distanceToSqr(eyes)))
                .orElse(null);
    }

    // ---- walking up to the door, on the wearer's client

    /** How near the entry's spot the walk up to it ends, blocks. */
    private static final double ARRIVED = 0.12;
    /** Within this the walk slows down, so as to stop on the spot, blocks. */
    private static final double SLOW_DOWN = 0.5;
    /** Ticks of getting no nearer after which the walk gives up and gets in from where it is. */
    private static final int STALL_TICKS = 20;

    /** On the wearer's client, the walk up to an entry the key was pressed at, until they are on its spot. */
    @Nullable
    private transient Walk walk;

    /**
     * On the wearer's client: starts walking them up to the entry the key would get in by, when it has a way in to play
     * and they are not on its spot yet. The way in starts from that spot, and turns them the way it faces.
     *
     * @return false when there is nothing to walk to, for the key to ask at once
     */
    private boolean walkUp(Entity host) {
        if (host.isPassenger() || SeatWayAbility.isOnTheWay(host)) {
            return false;
        }
        Seats.Entry entry = Seats.entryFor(host);
        if (!playsWayIn(host, entry)) {
            return false;
        }
        Walk started = new Walk(entry.body(), entry.entry(), entry.seat());
        if (started.arrived(host)) {
            return false;
        }
        host.setSprinting(false);
        walk = started;
        return true;
    }

    /**
     * On the wearer's client, each tick of the walk: once on the spot, the way in; given up when the entry is no longer
     * one to get in by, and cut short when they get no nearer (something in the way), the montage's start taking them
     * the rest.
     */
    private void walkOn(Entity host) {
        Walk going = walk;
        SeatEntryComponent entry = going.entry;
        if (host.isPassenger()
                || !entry.isActive()
                || entry.position() == null
                || entry.getFreeSeat() != going.seat
                || Seats.speedOf(going.body) > entry.maxBodySpeed) {
            walk = null;
            return;
        }
        double distance = going.distance(host);
        boolean stalled = false;
        if (distance < going.nearest - 0.02) {
            going.nearest = distance;
            going.stalled = 0;
        } else {
            stalled = ++going.stalled > STALL_TICKS;
        }
        if (going.arrived(host) || stalled) {
            walk = null;
            getInOrOut();
        }
    }

    /**
     * On the wearer's client, as their movement keys are read for the tick: while they walk up to an entry, the walk's
     * push in place of the keys', toward its spot whichever way they look. A movement key of their own ends the walk,
     * and the keys are theirs again.
     *
     * <p>The look is left alone, the body turning to where it walks as it does on the keys: a player's view is their
     * turn itself, read every frame and not eased between ticks, so turning it a tick at a time jerks the view, and
     * fights the mouse.
     *
     * @param ownKeys whether the wearer pressed a movement key of their own this tick
     * @return the push as the keys give it, {@code (left, forward)}; null while not walking up
     */
    @Nullable
    public Vec2 walkPush(Entity host, boolean ownKeys) {
        Walk going = walk;
        if (going == null) {
            return null;
        }
        Vec3 spot = going.entry.position();
        if (ownKeys || spot == null) {
            walk = null;
            return null;
        }
        double dx = spot.x - host.getX();
        double dz = spot.z - host.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance <= ARRIVED) {
            return Vec2.ZERO;
        }
        float push = (float) Math.min(1.0, distance / SLOW_DOWN);
        float yaw = host.getYRot();
        float sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        float cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
        // the keys' push turned with the wearer, as Entity.getInputVector turns it: forward along the look, left to
        // its left
        float forward = (float) ((-dx * sin + dz * cos) / distance) * push;
        float left = (float) ((dx * cos + dz * sin) / distance) * push;
        return new Vec2(left, forward);
    }

    /** On the wearer's client: whether they are walking up to an entry the key was pressed at. */
    public boolean isWalkingUp() {
        return walk != null;
    }

    /** A walk up to an entry. */
    private static final class Walk {
        final Entity body;
        final SeatEntryComponent entry;
        final SeatComponent seat;
        double nearest = Double.MAX_VALUE;
        int stalled;

        Walk(Entity body, SeatEntryComponent entry, SeatComponent seat) {
            this.body = body;
            this.entry = entry;
            this.seat = seat;
        }

        double distance(Entity host) {
            Vec3 spot = entry.position();
            return spot == null ? Double.MAX_VALUE : Math.hypot(spot.x - host.getX(), spot.z - host.getZ());
        }

        boolean arrived(Entity host) {
            return distance(host) <= ARRIVED;
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null) {
            return;
        }
        holdLetThrough(host);
        if (!host.level().isClientSide) {
            return;
        }
        if (getInAction.isEmpty() || !ESEntityRuntime.isLocallyControlled(host)) {
            keyHeld = false;
            walk = null;
            prompt(null);
            busy(false);
            return;
        }
        boolean onTheWay = SeatWayAbility.isOnTheWay(host);
        boolean sneaking = host.isShiftKeyDown();
        if (onTheWay && sneaking && !sneakHeld) {
            // a sneak on the way gives it up where it is, as a sneak gets off what is ridden; pressed, not held: one
            // sneaking (or with sneak toggled) as they set off keeps going
            SeatWayAbility.giveUp(host);
        }
        sneakHeld = sneaking;
        boolean held = ActionSource.Holder.get().state(getInAction.ref()).value().x() != 0f;
        if (held && !keyHeld && !onTheWay) {
            if (walk != null) {
                // the key again on the way to the door: not getting in after all
                walk = null;
            } else if (!walkUp(host)) {
                getInOrOut();
            }
        }
        keyHeld = held;
        if (walk != null) {
            walkOn(host);
        }
        boolean busy = onTheWay || walk != null;
        busy(busy);
        prompt(busy ? null : Seats.entryFor(host));
    }

    /** Puts up the prompt of the entry the key would get in by, taking down the one it showed before. */
    private void prompt(@Nullable Seats.Entry entry) {
        SeatEntryComponent now = entry == null ? null : entry.entry();
        if (prompting != null && prompting != now) {
            prompting.showPrompt(null);
        }
        prompting = now;
        if (entry != null) {
            now.showPrompt(entry.seat());
        }
    }

    /** On the wearer's client, the entry whose prompt is up, or null. */
    @Nullable
    public SeatEntryComponent promptingEntry() {
        return prompting;
    }

    // ---- the hands and the dashboard, on each client

    @Override
    public void updateFrame(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide) {
            return;
        }
        SeatComponent seat = SeatLibrary.getSeat(host);
        // on the way out the montage has the arms, and there is no driving any more, though the server's word that the
        // rider is off may be on its way still: the seat is kept for them on the way
        if (seat != null && seat.reservedById() == host.getId()) {
            seat = null;
        }
        hands(host, seat);
        Entity body = host.getVehicle();
        dashboard(
                seat != null && seat.driver && body != null
                                && ESEntityRuntime.mover(body) instanceof VehicleMovementComponent mover
                        ? mover
                        : null);
    }

    /**
     * Switched off while driving, the dashboard goes and the hands let go, as when getting out; on foot, the prompt;
     * on the way in or out, the busy context. A body still letting the wearer through stops at once: nothing would
     * stop it after.
     */
    @Override
    public void onDisable() {
        Entity host = hostEntity();
        if (host != null && host.level().isClientSide) {
            hands(host, null);
            dashboard(null);
            prompt(null);
            busy(false);
        }
        if (host != null && letThrough != null) {
            Body.of(host).ignoreWhenMoving(letThrough, false);
        }
        letThrough = null;
        keyHeld = false;
        walk = null;
    }

    private void hands(Entity host, @Nullable SeatComponent seat) {
        ESObject left = seat == null ? null : seat.getLeftHand();
        ESObject right = seat == null ? null : seat.getRightHand();
        boolean holding = left != null && right != null;
        seeArms(holding ? ESEntityRuntime.find(host, PlayerSkinComponent.class) : null);
        ESObject self = owner();
        AnimLayerOverlayComponent overlay = self == null ? null : self.getComponent(AnimLayerOverlayComponent.class);
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(host, AnimationBlueprintComponent.class);
        if (overlay == null || blueprint == null || overlay.blueprintRef().isEmpty()) {
            return;
        }
        AnimGraphInstance instance = blueprint.linkedInstances().get(overlay.blueprintRef());
        ESObject rig = blueprint.poseRoot();
        if (instance == null || rig == null) {
            return;
        }
        setFloat(instance, HANDS_ON_WHEEL, holding ? 1f : 0f);
        if (!holding) {
            return;
        }
        float partialTicks = FrameTime.partialTicks();
        Vec3 origin = host.getPosition(partialTicks);
        rig.levelMatrix(rigToLevel, partialTicks, origin.x, origin.y, origin.z).invert();
        setPoint(instance, LEFT_HAND, left.levelPosition(partialTicks), origin);
        setPoint(instance, RIGHT_HAND, right.levelPosition(partialTicks), origin);
    }

    /**
     * Has the arms of {@code body} seen by whoever looks out of it, in the level, where the wheel is; those of the
     * body before it no more. Arms the body shows from inside by itself are left as they are.
     */
    private void seeArms(@Nullable PlayerSkinComponent body) {
        if (body != armsOf) {
            for (MeshRendererBase arm : armsSeen) {
                arm.perspectiveSettings().firstPerson = FirstPersonRender.HIDE;
            }
            armsSeen.clear();
            arms.clear();
            armsOf = body;
            armsOf(body, arms);
        }
        // every frame: something else that showed them, a weapon held before the eyes, hides them again as it is done
        for (MeshRendererBase arm : arms) {
            if (arm.firstPersonRender() == FirstPersonRender.HIDE) {
                arm.perspectiveSettings().firstPerson = FirstPersonRender.WORLD;
                if (!armsSeen.contains(arm)) {
                    armsSeen.add(arm);
                }
            }
        }
    }

    private static void armsOf(@Nullable PlayerSkinComponent body, List<MeshRendererBase> dest) {
        ESObject on = body == null ? null : body.owner();
        if (on == null) {
            return;
        }
        for (List<ESObjectRef> each : List.of(body.wideArms(), body.slimArms())) {
            for (ESObjectRef ref : each) {
                ESObject object = ref.resolve(on.root());
                MeshRendererBase arm = object == null ? null : object.getComponent(MeshRendererBase.class);
                if (arm != null) {
                    dest.add(arm);
                }
            }
        }
    }

    private static void setFloat(AnimGraphInstance instance, String name, float value) {
        int slot = instance.paramIndex(name);
        if (slot >= 0) {
            instance.setFloat(slot, value);
        }
    }

    /** A point in the level written as the rig sees it: a vector variable is three slots, x, y and z. */
    private void setPoint(AnimGraphInstance instance, String name, Vec3 point, Vec3 origin) {
        int slot = instance.paramIndex(name);
        if (slot < 0) {
            return;
        }
        rigToLevel.transformPosition(
                (float) (point.x - origin.x), (float) (point.y - origin.y), (float) (point.z - origin.z), inRig);
        instance.setFloat(slot, inRig.x);
        instance.setFloat(slot + 1, inRig.y);
        instance.setFloat(slot + 2, inRig.z);
    }

    private void dashboard(@Nullable VehicleMovementComponent driving) {
        ESObject self = owner();
        HUDComponent hud = self == null ? null : self.getComponent(HUDComponent.class);
        ModularUI ui = hud == null ? null : hud.userWidget();
        UIElement root = ui == null ? null : ui.getElementById(DASHBOARD);
        if (root == null) {
            return;
        }
        boolean show = driving != null;
        if (root != dashboardSet || show != dashboardShown) {
            if (root != dashboardSet) {
                nitroShown = NITRO_READY;
            }
            dashboardSet = root;
            dashboardShown = show;
            root.setDisplay(show);
        }
        if (driving == null) {
            return;
        }
        text(ui, SPEED, String.valueOf(Math.round(Math.abs(driving.getForwardSpeedKmh()))));
        text(ui, GEAR, gearName(driving.getCurrentGear()));
        text(ui, RPM, String.valueOf(Math.round(driving.getEngineRotationSpeed())));
        nitro(ui, driving);
    }

    private void nitro(ModularUI ui, VehicleMovementComponent driving) {
        UIElement row = ui.getElementById(NITRO_ROW);
        if (row != null) {
            row.setDisplay(driving.settings().get(VehicleNitroSettings.TYPE).enabled);
        }
        UIElement bar = ui.getElementById(NITRO);
        if (bar == null) {
            return;
        }
        bar.layout(layout -> layout.widthPercent(100f * driving.getNitroCharge()));
        int colour = driving.isNitroSpent() ? NITRO_SPENT : driving.getNitroBoost() > 0f ? NITRO_BURNING : NITRO_READY;
        if (colour != nitroShown) {
            nitroShown = colour;
            bar.style(style -> style.backgroundTexture(new ColorRectTexture(colour)));
        }
    }

    /** A gear as a gearstick shows it: R for reverse, N for none. */
    public static String gearName(int gear) {
        return gear < 0 ? "R" : gear == 0 ? "N" : String.valueOf(gear);
    }

    private static void text(ModularUI ui, String id, String value) {
        if (ui.getElementById(id) instanceof Label label && !value.equals(label.getValue().getString())) {
            label.setValue(Component.literal(value));
        }
    }

    /** Whether the dashboard is up on this client. */
    @ScriptCallable(pure = true)
    public boolean isDashboardShown() {
        return dashboardSet != null && dashboardShown;
    }

    public void setGetInAction(@Nullable AssetRef action) {
        getInAction = action == null ? AssetRef.EMPTY : action;
    }

    public void setBusyContext(@Nullable AssetRef context) {
        busyContext = context == null ? AssetRef.EMPTY : context;
    }
}
