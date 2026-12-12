package com.lowdragmc.esexamples.riding;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.core.montage.MontageRootMotion;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Narrowphase;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A seat's way in and out through one of its body's entries, played: put beside the seat, it has a rider who gets in
 * at {@link #entry} play {@link #riderGetIn}, which takes them from where they stand there into the seat, and the body
 * {@link #bodyGetIn} beside it, the door opening and shutting in step; getting out, {@link #riderGetOut} and
 * {@link #bodyGetOut} the other way. A rider who gets in by another entry, or has nothing to play the montage on, sits
 * down at once, as everybody does in a seat without one.
 *
 * <p>On the way in or out the rider rides the body already, or still: the seat is theirs, so it is given to nobody
 * else, and the body carries them, a car pushed while they climb in included. Where they are is the montage's own
 * travel (its root motion) from where it starts, the entry going in and the seat coming out, as far as it has played on
 * that machine: every side places the rider by its own copy of the montage, so the body and the animation drawn on it
 * agree. Where the rider really stood is pulled onto the start over the first {@link #alignIn} seconds, and the end of
 * the travel onto where it should end (the seat, the entry) over the last {@link #alignOut}: the montage need not have
 * been made for this very car, nor the key pressed on the very spot.
 *
 * <p>Steering waits for the seat: the body is the rider's to steer once they sit in it
 * ({@link Seats#controllingPassenger}), and the seat's {@link SeatMontageComponent} leaves the door to this meanwhile.
 *
 * <p>The server starts the way and ends it: it plays the montages, says which way the rider is going ({@link #isMoving},
 * sent to every client), and when the rider's montage has played seats them, or takes them off at the entry. The
 * rider's own client may have started the rider's montage first, under the prediction key it sent with its request
 * ({@link DriverComponent}), and the server's play under that key is the same play.
 *
 * <p>A rider who gets off on the way (a sneak) is left standing where the way had them ({@link #whereLeft}), not taken
 * to the entry.
 */
@ScriptClass(category = "es_riding")
public class SeatTransitionComponent extends ESComponent {

    public static final String TYPE = "es_examples:seat_transition";

    /** Getting in, or out. */
    public enum Way {
        IN,
        OUT
    }

    /** The entry the way in starts at and the way out ends at, an object of the same prefab; unset, the seat's exit. */
    @Configurable(name = "es_examples.seat_transition.entry", tips = "es_examples.seat_transition.entry.tips")
    private ESObjectRef entry = new ESObjectRef();

    @Configurable(name = "es_examples.seat_transition.rider_in", tips = "es_examples.seat_transition.rider_in.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef riderGetIn = AssetRef.EMPTY;

    @Configurable(name = "es_examples.seat_transition.rider_out", tips = "es_examples.seat_transition.rider_out.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef riderGetOut = AssetRef.EMPTY;

    @Configurable(name = "es_examples.seat_transition.body_in", tips = "es_examples.seat_transition.body_in.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef bodyGetIn = AssetRef.EMPTY;

    @Configurable(name = "es_examples.seat_transition.body_out", tips = "es_examples.seat_transition.body_out.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef bodyGetOut = AssetRef.EMPTY;

    /** Seconds from the start by which the rider is on the montage's start, wherever they stood. */
    @Configurable(name = "es_examples.seat_transition.align_in", tips = "es_examples.seat_transition.align_in.tips")
    @ConfigNumber(range = {0f, 10f})
    public float alignIn = 0.3f;

    /** Seconds before the end over which the montage's end is pulled onto the seat, or the entry. */
    @Configurable(name = "es_examples.seat_transition.align_out", tips = "es_examples.seat_transition.align_out.tips")
    @ConfigNumber(range = {0f, 10f})
    public float alignOut = 0.6f;

    /**
     * Seconds the way out's last frame is held once the rider is off the body, before it fades out: the time the rider's
     * own animation takes to stand them up under it, which is what shows through the fade.
     */
    @Configurable(name = "es_examples.seat_transition.hold_out", tips = "es_examples.seat_transition.hold_out.tips")
    @ConfigNumber(range = {0f, 2f})
    public float holdOut = 0.25f;

    /** The shortest pull onto the start: a rider seated late (a slow connection) is not jerked there in a tick. */
    private static final float SHORTEST_ALIGN = 0.15f;

    /** How fast a rider's montage of the way fades when stopped: got off on the way, or after the way out. */
    static final float STOP_BLEND = 0.2f;

    /** {@link #moving} with nobody on the way. */
    private static final int STILL = 0;

    /** Which way the seat's rider is going, {@code Way.ordinal() + 1}, or {@link #STILL}: the server's word. */
    private int moving = STILL;

    /** On the server, the rider on the way and their montage's instance. */
    private transient int movingRider = SeatComponent.EMPTY;

    private transient int riderInstance = -1;

    /** On the server, the last rider out, whose way out's last frame is held for {@link #holdOut}. */
    @Nullable
    private transient Held held;

    /** This machine's placing of a rider on the way. */
    @Nullable
    private transient Track track;

    private final transient float[] travelled = new float[4];
    private final transient Vector3f scratch = new Vector3f();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(SeatTransitionComponent.class)
                .varInt("moving", ESStateField.NET, way -> way.moving, (way, value) -> way.moving = value);
    }

    /** The running one beside {@code seat}, or null. */
    @Nullable
    public static SeatTransitionComponent of(@Nullable SeatComponent seat) {
        ESObject object = seat == null ? null : seat.owner();
        SeatTransitionComponent way = object == null ? null : object.getComponent(SeatTransitionComponent.class);
        return way != null && way.isActive() ? way : null;
    }

    /** Whether {@code rider} is on their way into or out of the seat they ride, on this machine. */
    public static boolean isOnTheWay(Entity rider) {
        SeatTransitionComponent way = of(SeatLibrary.getSeat(rider));
        return way != null && way.isMoving(rider);
    }

    // ---- what it is

    /** The seat beside it, or null. */
    @Nullable
    public SeatComponent seat() {
        ESObject self = owner();
        return self == null ? null : self.getComponent(SeatComponent.class);
    }

    /** The entry its way starts and ends at: {@link #entry}, else the seat's exit; null when neither is an entry. */
    @Nullable
    public SeatEntryComponent entryComponent() {
        ESObject self = owner();
        if (self == null) {
            return null;
        }
        ESObject object = entry.resolve(self.root());
        if (object == null) {
            SeatComponent seat = seat();
            object = seat == null ? null : seat.exitObject();
        }
        return object == null ? null : object.getComponent(SeatEntryComponent.class);
    }

    /** Whether a rider getting in by {@code by} into its seat gets in this way. */
    public boolean startsAt(@Nullable SeatEntryComponent by) {
        return by != null && by == entryComponent() && !riderGetIn.isEmpty();
    }

    /**
     * Whether {@code rider} can be played this way now: something on them plays montages, the montage is there, and
     * the body goes no faster than its entry lets anybody in.
     */
    public boolean canPlay(Entity rider, Way way) {
        AssetRef montage = way == Way.IN ? riderGetIn : riderGetOut;
        SeatEntryComponent by = entryComponent();
        Entity body = hostEntity();
        return !montage.isEmpty()
                && by != null
                && body != null
                && Seats.speedOf(body) <= by.maxBodySpeed
                && ESEntityRuntime.find(rider, AnimationBlueprintComponent.class) != null
                && montage(montage) != null;
    }

    /** Whether somebody is on the way in or out: the server's word, the same on every machine. */
    @ScriptCallable(pure = true)
    public boolean isMoving() {
        return moving != STILL;
    }

    /** Which way the server says the rider is going, or null. */
    @Nullable
    public Way movingWay() {
        return moving == STILL ? null : Way.values()[moving - 1];
    }

    /**
     * Whether {@code rider} is on their way into or out of its seat on this machine: the server says so, or the
     * rider's own montage of it plays here (ahead of the server on the rider's own client, behind it on another).
     */
    public boolean isMoving(Entity rider) {
        SeatComponent seat = seat();
        return isMoving() && seat != null && seat.occupantId() == rider.getId() || playing(rider) != null;
    }

    // ---- the server's: starting and ending

    /**
     * Marks the seat as somebody's way in before they are put on the body, so the seat taken is not taken as a sitting
     * down ({@link SeatMontageComponent}); {@link #start} plays it, {@link #forget} takes it back.
     */
    void prepare(Entity rider, Way way) {
        movingRider = rider.getId();
        riderInstance = -1;
        setMoving(way.ordinal() + 1);
    }

    /** The way not taken: back to nobody moving. */
    void forget() {
        movingRider = SeatComponent.EMPTY;
        riderInstance = -1;
        setMoving(STILL);
    }

    /**
     * Plays the way for {@code rider}, who rides the body: their montage under {@code predictionKey} (the one their
     * client played it under, or 0) and the body's. The server's.
     *
     * @return whether the rider's montage plays; when it does not, nobody is on the way
     */
    boolean start(Entity rider, Way way, int predictionKey) {
        prepare(rider, way);
        MontagePlays.Played played = play(rider, way, false, predictionKey);
        if (!played.played()) {
            forget();
            return false;
        }
        riderInstance = played.instanceId();
        AssetRef door = way == Way.IN ? bodyGetIn : bodyGetOut;
        ESObject self = owner();
        if (!door.isEmpty() && self != null) {
            // not stopping the rest: one door's montage leaves the other door's playing
            MontagePlays.play(
                    self.tree(), null, false, self.name(), MontagePlays.blueprintOf(self), door.ref(), 1f, 0f, null,
                    false, 0, RootMotionMix.DEFAULT, "Seat Transition (body)");
        }
        return true;
    }

    /**
     * Plays the rider's montage of {@code way} on {@code rider}: on the server under the key the rider's client sent;
     * on the rider's client ahead of it, under a key of its own, which {@link MontagePlays.Played#key} answers.
     */
    MontagePlays.Played play(Entity rider, Way way, boolean predicting, int predictionKey) {
        ESObject self = owner();
        AssetRef montage = way == Way.IN ? riderGetIn : riderGetOut;
        if (self == null || montage.isEmpty()) {
            return MontagePlays.Played.NONE;
        }
        return MontagePlays.play(
                self.tree(), null, predicting, self.name(),
                ESEntityRuntime.find(rider, AnimationBlueprintComponent.class), montage.ref(), 1f, 0f, null, true,
                predictionKey, RootMotionMix.DEFAULT, way == Way.IN ? "Seat Transition (get in)"
                        : "Seat Transition (get out)");
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity body = hostEntity();
        if (body == null || body.level().isClientSide) {
            return;
        }
        letGo(deltaSeconds);
        if (moving == STILL || riderInstance < 0) {
            return;
        }
        SeatComponent seat = seat();
        Entity rider = seat == null ? null : seat.getOccupant();
        if (rider == null || rider.getId() != movingRider || rider.getVehicle() != body) {
            // got off on the way (a sneak, a command, a death): the montage would walk them on outside
            Entity gone = body.level().getEntity(movingRider);
            MontagePlayer player = gone == null ? null : montages(gone);
            if (player != null) {
                player.stopInstance(riderInstance, STOP_BLEND);
            }
            forget();
            return;
        }
        MontagePlayer player = montages(rider);
        MontageInstance playing = player == null ? null : player.instance(riderInstance);
        boolean over = playing == null
                || !playing.isValid()
                || playing.isInterrupted()
                || playing.position() >= playing.montage().length() - 1e-3f;
        if (!over) {
            return;
        }
        if (movingWay() == Way.OUT) {
            // still on the way while they are taken off, so the seat left is not a getting up of its own
            SeatLibrary.getOut(rider);
            // The way out holds its last frame until here (no blend-out of its own), and for holdOut after: faded out
            // at once, what showed through it was the rider's graph still sitting them down
            if (player != null && playing != null && playing.isValid()) {
                held = new Held(rider, riderInstance, holdOut);
            }
        }
        forget();
    }

    /** Switched off (the body gone), a way out held is let go now: nothing would let go of it after. */
    @Override
    public void onDisable() {
        super.onDisable();
        letGo(Float.POSITIVE_INFINITY);
    }

    /** The held way out of {@link #held}, faded out once held for long enough. */
    private void letGo(float deltaSeconds) {
        Held out = held;
        if (out == null) {
            return;
        }
        out.left -= deltaSeconds;
        if (out.left > 1e-4f) {
            return;
        }
        held = null;
        MontagePlayer player = out.rider.isRemoved() ? null : montages(out.rider);
        if (player != null) {
            player.stopInstance(out.instance, STOP_BLEND);
        }
    }

    /** A rider out, and their way out's montage, held for {@link #left} seconds more. */
    private static final class Held {
        final Entity rider;
        final int instance;
        float left;

        Held(Entity rider, int instance, float left) {
            this.rider = rider;
            this.instance = instance;
            this.left = left;
        }
    }

    private void setMoving(int value) {
        if (moving != value) {
            moving = value;
            markStateDirty();
        }
    }

    // ---- where the rider is, on every machine

    /** Where a rider's feet are and the way they face, in the level. */
    public record Placement(Vec3 feet, Quaternionf facing) {}

    /**
     * Where this machine has {@code rider} on their way into or out of the seat, or null while they are not on the
     * way: in their seat as usual.
     */
    @Nullable
    public Placement placement(Entity body, Entity rider) {
        SeatComponent seat = seat();
        if (seat == null) {
            return null;
        }
        MontageInstance instance = playing(rider);
        Way way;
        float t;
        if (instance != null) {
            way = instance.assetRef().equals(riderGetIn.ref()) ? Way.IN : Way.OUT;
            t = instance.position();
        } else if (isMoving() && seat.occupantId() == rider.getId()) {
            // the server says on the way, and nothing plays here: not yet, or no longer
            way = movingWay();
            Track held = track != null && track.rider == rider.getId() && track.way == way ? track : null;
            instance = held == null ? null : held.instance;
            t = held == null ? 0f : held.t;
        } else {
            track = null;
            return null;
        }
        Placement start = way == Way.IN ? entryPlacement() : seatedPlacement(seat, body, rider);
        Placement end = way == Way.IN ? seatedPlacement(seat, body, rider) : entryPlacement();
        if (start == null || end == null) {
            return null;
        }
        if (track == null || track.rider != rider.getId() || track.way != way) {
            track = new Track(rider.getId(), way, t);
            // The way out starts where the rider sat. The way in, where they stood against the path's start, in the
            // start's frame: where they stood as this tick began, not where their own tick has had them since — a
            // rider moving inside the body is pushed out of it, and only then put back in the seat
            if (way == Way.IN) {
                Placement path = along(start, instance, t);
                Vec3 off = new Vec3(rider.xo, rider.yo, rider.zo).subtract(path.feet);
                start.facing.transformInverse(new Vector3f((float) off.x, (float) off.y, (float) off.z), track.offset);
                track.yawOffset = Mth.wrapDegrees(bodyYaw(rider) - yawOf(path.facing));
            }
        }
        if (instance != null) {
            track.instance = instance;
            track.t = t;
        }
        return placeAt(start, end, instance, t, track);
    }

    /** Where {@code track}'s rider is {@code t} into their montage of it, going from {@code start} to {@code end}. */
    private Placement placeAt(
            Placement start, Placement end, @Nullable MontageInstance instance, float t, Track track) {
        Placement path = along(start, instance, t);
        float length = instance == null ? 0f : instance.montage().length();
        float span = Math.max(alignIn - track.t0, SHORTEST_ALIGN);
        float toStart = 1f - smooth((t - track.t0) / span);
        float toEnd = instance == null
                ? 0f
                : alignOut <= 0f ? (t >= length ? 1f : 0f) : smooth((t - (length - alignOut)) / alignOut);

        Vector3f standing = start.facing.transform(new Vector3f(track.offset)).mul(toStart);
        double x = path.feet.x + standing.x;
        double y = path.feet.y + standing.y;
        double z = path.feet.z + standing.z;
        float yaw = track.yawOffset * toStart;
        if (toEnd > 0f) {
            Placement whole = along(start, instance, length);
            x += (end.feet.x - whole.feet.x) * toEnd;
            y += (end.feet.y - whole.feet.y) * toEnd;
            z += (end.feet.z - whole.feet.z) * toEnd;
            yaw += Mth.wrapDegrees(yawOf(end.facing) - yawOf(whole.facing)) * toEnd;
        }
        // a turn to the right is a negative one about up (Orientation's yaw)
        return new Placement(new Vec3(x, y, z), path.facing.rotateY((float) Math.toRadians(-yaw)));
    }

    /**
     * Where {@code rider}, taken off the body on the way, is left standing: where they are, when that is clear of the
     * body and the blocks; else straight out of the body's side from there, the way the entry faces it, at the entry's
     * height, at the first spot that is — the least move that does; else, that blocked, the nearest spot on their way
     * that is, towards its outside end (back the way they came on the way in, on along it on the way out). Standing
     * where they are inside the body, its physics would throw them out of it. Null while they are not on the way on this
     * machine, or nowhere is clear.
     */
    @Nullable
    public Vec3 whereLeft(Entity body, LivingEntity rider) {
        Track held = track;
        SeatComponent seat = seat();
        if (held == null || held.rider != rider.getId() || seat == null) {
            return null;
        }
        float length = held.instance == null ? 0f : held.instance.montage().length();
        boolean back = held.way == Way.IN;
        if (back && held.t >= length - 1e-3f) {
            // sat down already, the montage only fading: the seat's exit, as for anybody getting off
            return null;
        }
        Vec3 here = rider.position();
        if (isClear(body, rider, here)) {
            return here;
        }
        Placement entry = entryPlacement();
        if (entry != null) {
            // the entry faces the body, along its facing's +Z as a rider does: out of the body is the other way
            Vector3f out = entry.facing.transform(new Vector3f(0f, 0f, -1f));
            double across = Math.hypot(out.x, out.z);
            for (double step = OUT_STEP; across > 1e-6 && step <= FURTHEST_OUT; step += OUT_STEP) {
                Vec3 feet = new Vec3(
                        here.x + out.x / across * step, entry.feet.y, here.z + out.z / across * step);
                if (isClear(body, rider, feet)) {
                    return feet;
                }
            }
        }
        Placement start = back ? entry : seatedPlacement(seat, body, rider);
        Placement end = back ? seatedPlacement(seat, body, rider) : entry;
        if (start == null || end == null) {
            return null;
        }
        float outside = back ? 0f : length;
        float t = held.t;
        while (t != outside) {
            t = back ? Math.max(t - SEARCH_STEP, 0f) : Math.min(t + SEARCH_STEP, length);
            Vec3 feet = placeAt(start, end, held.instance, t, held).feet();
            if (isClear(body, rider, feet)) {
                return feet;
            }
        }
        return null;
    }

    /** How far apart, in seconds of the montage, {@link #whereLeft} tries the spots on the way. */
    private static final float SEARCH_STEP = 0.05f;

    /** How far apart, and how far out of the body at most, {@link #whereLeft} tries the spots straight out, blocks. */
    private static final double OUT_STEP = 0.05;

    private static final double FURTHEST_OUT = 3.0;

    /**
     * How far clear of the body's solid shapes, sideways, a rider left on the way must stand, blocks. Only just clear
     * is not enough: the rider's own client sees the body where it last heard it was, and a rider in a body there is
     * pushed out of it whichever way is free — up onto it, or down into the ground.
     */
    private static final double CLEARANCE = 0.15;

    /** Whether {@code rider} standing at {@code feet} is clear of the blocks, and {@link #CLEARANCE} of the body. */
    private boolean isClear(Entity body, LivingEntity rider, Vec3 feet) {
        AABB box = rider.getDimensions(Pose.STANDING).makeBoundingBox(feet).deflate(1e-3);
        if (!DismountHelper.canDismountTo(body.level(), rider, box)) {
            return false;
        }
        ESObject self = owner();
        if (self == null) {
            return true;
        }
        AABB room = box.inflate(CLEARANCE, 0, CLEARANCE);
        EsShape shape = new EsShape();
        for (ColliderComponent collider : self.root().getComponentsInChildren(ColliderComponent.class, new ArrayList<>())) {
            if (!collider.isActive() || !collider.isPhysicsCollisionEnabled()) {
                continue;
            }
            Vec3 at = collider.worldPositionAbsolute();
            if (Narrowphase.overlaps(collider.worldShape(shape), collider.worldRotation(), at.x, at.y, at.z, room)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Where the montage's travel has taken a rider by {@code t} from {@code start}: its root motion, turned to the
     * level as a mover turns it ({@code MontageRootMotionMove}: the model's half turn, then the facing).
     */
    private Placement along(Placement start, @Nullable MontageInstance instance, float t) {
        float[] moved = travelled;
        moved[0] = moved[1] = moved[2] = moved[3] = 0f;
        if (instance != null && t > 0f) {
            MontageRootMotion.accumulate(
                    instance.montage(), index -> instance.clip(0, index), 0f, t, moved, scratch, true);
        }
        Vector3f step = start.facing.transform(new Vector3f(-moved[0], moved[1], -moved[2]));
        return new Placement(
                start.feet.add(step.x, step.y, step.z), new Quaternionf(start.facing).rotateY(moved[3]));
    }

    /** Where a rider stands at the entry, facing the body. */
    @Nullable
    private Placement entryPlacement() {
        SeatEntryComponent by = entryComponent();
        ESObject object = by == null ? null : by.owner();
        return object == null ? null : new Placement(object.levelPosition(), Seats.facingOf(object));
    }

    /** Where a rider sitting in the seat stands and faces. */
    @Nullable
    private static Placement seatedPlacement(SeatComponent seat, Entity body, Entity rider) {
        Quaternionf facing = Seats.facingOf(seat);
        Vec3 feet = facing == null ? null : Seats.seatedFeet(seat, body, rider, facing);
        return feet == null ? null : new Placement(feet, facing);
    }

    /** The rider's montage of this way that is playing here, or null — one blending out at its end included. */
    @Nullable
    private MontageInstance playing(Entity rider) {
        MontagePlayer player = montages(rider);
        if (player == null) {
            return null;
        }
        for (int i = player.instances().size() - 1; i >= 0; i--) {
            MontageInstance instance = player.instances().get(i);
            if (instance.isValid() && !instance.isInterrupted() && isOurs(instance.assetRef())) {
                return instance;
            }
        }
        return null;
    }

    private boolean isOurs(String ref) {
        return !ref.isEmpty() && (ref.equals(riderGetIn.ref()) || ref.equals(riderGetOut.ref()));
    }

    @Nullable
    private static MontagePlayer montages(Entity rider) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(rider, AnimationBlueprintComponent.class);
        return blueprint == null ? null : blueprint.montages();
    }

    @Nullable
    private Montage montage(AssetRef ref) {
        PrefabInstance tree = tree();
        return tree == null ? null : tree.assets().get(ESAssetKinds.MONTAGE, ref.ref());
    }

    private static float bodyYaw(Entity rider) {
        return rider instanceof LivingEntity living ? living.yBodyRot : rider.getYRot();
    }

    private static float yawOf(Quaternionf facing) {
        return Orientation.yawPitchRollOf(facing, new Vector3f()).x;
    }

    /** Eased in and out: 0 up to 0, 1 from 1. */
    private static float smooth(float x) {
        float t = Mth.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /** One rider's way on this machine: where they stood against its start, and how far its montage has played. */
    private static final class Track {
        final int rider;
        final Way way;
        /** How far the montage had played when this machine first placed them. */
        final float t0;

        final Vector3f offset = new Vector3f();
        float yawOffset;

        @Nullable
        MontageInstance instance;

        float t;

        Track(int rider, Way way, float t0) {
            this.rider = rider;
            this.way = way;
            this.t0 = t0;
            this.t = t0;
        }
    }

    // ---- settings

    public ESObjectRef entry() {
        return entry;
    }

    @ConfigSetter(field = "entry")
    public void setEntry(@Nullable ESObjectRef ref) {
        entry = ref == null ? new ESObjectRef() : ref;
    }

    public AssetRef riderGetIn() {
        return riderGetIn;
    }

    public void setRiderGetIn(@Nullable AssetRef montage) {
        riderGetIn = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef riderGetOut() {
        return riderGetOut;
    }

    public void setRiderGetOut(@Nullable AssetRef montage) {
        riderGetOut = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef bodyGetIn() {
        return bodyGetIn;
    }

    public void setBodyGetIn(@Nullable AssetRef montage) {
        bodyGetIn = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef bodyGetOut() {
        return bodyGetOut;
    }

    public void setBodyGetOut(@Nullable AssetRef montage) {
        bodyGetOut = montage == null ? AssetRef.EMPTY : montage;
    }
}
