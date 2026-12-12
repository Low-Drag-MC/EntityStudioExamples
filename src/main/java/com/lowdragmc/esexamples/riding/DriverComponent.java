package com.lowdragmc.esexamples.riding;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgTypes;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.ActionSource;
import com.lowdragmc.entitystudio.runtime.input.MappingContexts;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.Comparator;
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
 * to the entry's spot and turns them the way it faces, where the way in starts; a movement key of theirs, or the key
 * again, stops the walk. Then the wearer's machine plays the way, ahead of the server, under a prediction key sent with
 * the request; the server plays it under the same key, or sends the key back and the play is taken back. While the
 * wearer gets in or out the {@link #busyContext} is added (its clicks off), the prompt and the dashboard are down, the
 * hands are the montage's, and the key does nothing.
 *
 * <p>The hands are the job of the Anim Layer Overlay beside it, whose blueprint reaches the arms to two points: this
 * writes the seat's two hand targets into that blueprint's {@link #LEFT_HAND} and {@link #RIGHT_HAND}, and
 * {@link #HANDS_ON_WHEEL} 1 while there are targets to reach. The points are written in the rig's own frame, not the
 * level's: the wheel hardly moves against the driver, so a point written after the blueprint has already run this
 * frame is still in the right place, where a level position would be a frame behind a car going fast.
 *
 * <p>The dashboard is the HUD beside it: its labels {@link #SPEED}, {@link #GEAR} and {@link #RPM} written each frame,
 * shown only while driving.
 */
@ScriptClass(category = "es_examples.vehicle")
public class DriverComponent extends ESComponent {

    public static final String TYPE = "es_examples:driver";

    /** The overlay blueprint's variables this writes. */
    public static final String LEFT_HAND = "LeftHand";

    public static final String RIGHT_HAND = "RightHand";
    public static final String HANDS_ON_WHEEL = "HandsOnWheel";

    /** The dashboard's elements this writes, by id. */
    public static final String DASHBOARD = "dashboard";

    public static final String SPEED = "speed";
    public static final String GEAR = "gear";
    public static final String RPM = "rpm";

    private static final String GET_IN_OR_OUT = "get_in_or_out";
    private static final String REFUSED = "get_in_or_out_refused";

    @Configurable(name = "es_examples.driver.action", tips = "es_examples.driver.action.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef getInAction = AssetRef.EMPTY;

    @Configurable(name = "es_examples.driver.reach", tips = "es_examples.driver.reach.tips")
    @ConfigNumber(range = {0f, 16f})
    public float reach = 4f;

    /** The input context the wearer's machine adds while they get in or out, for its clicks. */
    @Configurable(name = "es_examples.driver.busy_context", tips = "es_examples.driver.busy_context.tips")
    @ESAssetRef(ESAssetKinds.INPUT_CONTEXT_ID)
    private AssetRef busyContext = AssetRef.EMPTY;

    /**
     * How long the wearer's machine waits for the server to put them on the body they started getting into, ticks:
     * past it, a request lost or refused without a word, the montage it played ahead is taken back.
     */
    private static final int ANSWER_TICKS = 40;

    private transient boolean keyHeld;
    /** On the wearer's client, the way in or out it played ahead of the server, until it plays out. */
    @Nullable
    private transient Predicted predicted;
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
                        RpcArgs.of(RpcArgTypes.INT),
                        (self, args, call) -> self.getInOrOut((Integer) args[0]),
                        // a player's own key, nobody else's
                        (self, args, call) -> call.sender() != null && call.sender() == self.hostEntity())
                .client(REFUSED, RpcArgs.of(RpcArgTypes.INT), (self, args, call) -> self.takeBack((Integer) args[0]));
    }

    // ---- getting in and out

    /**
     * Gets out of what the wearer rides, or in: by the entry they stand at ({@link Seats#entryFor}), into the seat it
     * gives; else, into the nearest body in reach that has seats and no entry. A seat's way in and out is played
     * where it has one ({@link SeatTransitionComponent}). The server's to do; a client's call asks it, playing the
     * wearer's way in or out ahead of the answer.
     *
     * @return on the server, whether the wearer got in or out, or is on the way; on a client, whether it asked
     */
    @ScriptCallable(keywords = {"enter", "exit", "vehicle", "seat"})
    public boolean getInOrOut() {
        Entity host = hostEntity();
        if (host == null) {
            return false;
        }
        if (host.level().isClientSide) {
            return ask(host);
        }
        return getInOrOut(0);
    }

    /**
     * The server's half of {@link #getInOrOut()}, for a request whose way in or out the wearer's client played ahead
     * under {@code predictionKey} (0 for none). A key the server played nothing under is sent back, for the client to
     * take its play back.
     */
    public boolean getInOrOut(int predictionKey) {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide) {
            return false;
        }
        boolean done;
        if (host.isPassenger()) {
            done = SeatLibrary.getOutThrough(host, predictionKey);
        } else {
            Seats.Entry entry = Seats.entryFor(host);
            if (entry != null) {
                done = SeatLibrary.getInThrough(host, entry, predictionKey);
            } else {
                Entity body = nearestWithSeats(host);
                done = body != null && SeatLibrary.getIn(host, body, null);
            }
        }
        if (predictionKey != 0 && !playsUnder(host, predictionKey)) {
            rpc(REFUSED, predictionKey);
        }
        return done;
    }

    /**
     * On the wearer's client: asks the server, playing first the way in or out it will play (the same questions,
     * asked here), so the key answers at once. Nothing while the wearer is on the way already.
     */
    private boolean ask(Entity host) {
        if (predicted != null || SeatTransitionComponent.isOnTheWay(host)) {
            return false;
        }
        SeatTransitionComponent way;
        SeatTransitionComponent.Way which;
        if (host.isPassenger()) {
            way = SeatTransitionComponent.of(SeatLibrary.getSeat(host));
            which = SeatTransitionComponent.Way.OUT;
        } else {
            Seats.Entry entry = Seats.entryFor(host);
            way = entry == null ? null : SeatTransitionComponent.of(entry.seat());
            if (way != null && !way.startsAt(entry.entry())) {
                way = null;
            }
            which = SeatTransitionComponent.Way.IN;
        }
        int key = 0;
        if (way != null && !way.isMoving() && way.canPlay(host, which)) {
            MontagePlays.Played played = way.play(host, which, true, 0);
            if (played.played()) {
                key = played.key();
                predicted = new Predicted(way, which, key, host.level().getGameTime());
            }
        }
        return rpc(GET_IN_OR_OUT, key);
    }

    /** The server refused what this client played ahead under {@code key}: taken back. */
    private void takeBack(int key) {
        Entity host = hostEntity();
        MontagePlayer player = host == null ? null : montages(host);
        MontageInstance instance = player == null ? null : player.instanceByPredictionKey(key);
        if (instance != null && instance.isValid()) {
            player.stopInstance(instance.instanceId(), MontagePlays.PREDICTION_REJECT_FADE_SECONDS);
        }
        if (predicted != null && predicted.key == key) {
            predicted = null;
        }
    }

    /**
     * On the wearer's client, each tick, as the server stops its own play (a montage played ahead is not stopped by
     * the server's word): the way in given up when the wearer was put on no body to go with it, or got off it on the
     * way; the way out, which holds its last frame, ended once the wearer is off the body, at its end or before.
     */
    private void watchPredicted(Entity host) {
        Predicted mine = predicted;
        if (mine == null) {
            return;
        }
        MontagePlayer player = montages(host);
        MontageInstance instance = player == null ? null : player.instanceByPredictionKey(mine.key);
        if (instance == null || !instance.isValid() || instance.isInterrupted()) {
            predicted = null;
            return;
        }
        boolean riding = host.getVehicle() != null && host.getVehicle() == mine.way.hostEntity();
        mine.rode |= riding;
        boolean over = mine.which == SeatTransitionComponent.Way.IN
                ? mine.rode ? !riding : host.level().getGameTime() - mine.since > ANSWER_TICKS
                : !riding;
        if (over) {
            player.stopInstance(instance.instanceId(), SeatTransitionComponent.STOP_BLEND);
            predicted = null;
        }
    }

    private static boolean playsUnder(Entity host, int key) {
        MontagePlayer player = montages(host);
        MontageInstance instance = player == null ? null : player.instanceByPredictionKey(key);
        return instance != null && instance.isValid();
    }

    @Nullable
    private static MontagePlayer montages(Entity host) {
        AnimationBlueprintComponent blueprint = ESEntityRuntime.find(host, AnimationBlueprintComponent.class);
        return blueprint == null ? null : blueprint.montages();
    }

    /** A way in or out this client played ahead of the server. */
    private static final class Predicted {
        final SeatTransitionComponent way;
        final SeatTransitionComponent.Way which;
        final int key;
        final long since;
        /** Whether the wearer has been on the body since. */
        boolean rode;

        Predicted(SeatTransitionComponent way, SeatTransitionComponent.Way which, int key, long since) {
            this.way = way;
            this.which = which;
            this.key = key;
            this.since = since;
        }
    }

    /** On the wearer's client: whether they are on their way in or out, ahead of the server or with it. */
    public boolean isGettingInOrOut() {
        Entity host = hostEntity();
        return predicted != null || host != null && SeatTransitionComponent.isOnTheWay(host);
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
    /** How near the way the entry faces the turn to it ends, degrees. */
    private static final float FACING_OK = 8f;
    /** Nearer than this the walker turns to face the way the entry faces rather than the way they walk, blocks. */
    private static final double TURN_TO_BODY = 0.8;
    /** How far the walker turns in a tick, degrees. */
    private static final float TURN_RATE = 20f;
    /** Within this the walk slows down, so as to stop on the spot, blocks. */
    private static final double SLOW_DOWN = 0.5;
    /** Ticks of getting no nearer after which the walk gives up and gets in from where it is. */
    private static final int STALL_TICKS = 20;

    /** On the wearer's client, the walk up to an entry the key was pressed at, until they are on its spot. */
    @Nullable
    private transient Walk walk;

    /**
     * On the wearer's client: starts walking them up to the entry the key would get in by, when it has a way in to play
     * and they are not on its spot facing the way it faces yet. The way in starts from that spot.
     *
     * @return false when there is nothing to walk to, for the key to ask at once
     */
    private boolean walkUp(Entity host) {
        if (host.isPassenger() || predicted != null || SeatTransitionComponent.isOnTheWay(host)) {
            return false;
        }
        Seats.Entry entry = Seats.entryFor(host);
        SeatTransitionComponent way = entry == null ? null : SeatTransitionComponent.of(entry.seat());
        if (way == null
                || !way.startsAt(entry.entry())
                || way.isMoving()
                || !way.canPlay(host, SeatTransitionComponent.Way.IN)) {
            return false;
        }
        Walk started = new Walk(entry.body(), entry.entry(), entry.seat(), way);
        if (started.arrived(host)) {
            return false;
        }
        host.setSprinting(false);
        walk = started;
        return true;
    }

    /**
     * On the wearer's client, each tick of the walk: once on the spot facing the way the entry does, the key's request;
     * given up when the entry is no longer one to get in by, and cut short when they get no nearer (something in the
     * way), the montage's start taking them the rest.
     */
    private void walkOn(Entity host) {
        Walk going = walk;
        SeatEntryComponent entry = going.entry;
        if (host.isPassenger()
                || !entry.isActive()
                || entry.position() == null
                || entry.getFreeSeat() != going.seat
                || going.way.isMoving()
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
            ask(host);
        }
    }

    /**
     * On the wearer's client, as their movement keys are read for the tick: while they walk up to an entry, the walk's
     * push in place of the keys', the wearer turned toward where they go and, near the spot, the way the entry faces.
     * A movement key of their own ends the walk, and the keys are theirs again.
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
        float want = distance > TURN_TO_BODY ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : going.facing();
        float yaw = host.getYRot() + Mth.clamp(Mth.wrapDegrees(want - host.getYRot()), -TURN_RATE, TURN_RATE);
        host.setYRot(yaw);
        host.setYHeadRot(yaw);
        if (distance <= ARRIVED) {
            return Vec2.ZERO;
        }
        float push = (float) Math.min(1.0, distance / SLOW_DOWN);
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
        final SeatTransitionComponent way;
        double nearest = Double.MAX_VALUE;
        int stalled;

        Walk(Entity body, SeatEntryComponent entry, SeatComponent seat, SeatTransitionComponent way) {
            this.body = body;
            this.entry = entry;
            this.seat = seat;
            this.way = way;
        }

        /** The way the entry faces, as a yaw. */
        float facing() {
            ESObject object = entry.owner();
            return object == null ? 0f : Orientation.yawPitchRollOf(Seats.facingOf(object), new Vector3f()).x;
        }

        double distance(Entity host) {
            Vec3 spot = entry.position();
            return spot == null ? Double.MAX_VALUE : Math.hypot(spot.x - host.getX(), spot.z - host.getZ());
        }

        boolean arrived(Entity host) {
            return distance(host) <= ARRIVED && Math.abs(Mth.wrapDegrees(host.getYRot() - facing())) <= FACING_OK;
        }
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide) {
            return;
        }
        if (getInAction.isEmpty() || !ESEntityRuntime.isLocallyControlled(host)) {
            keyHeld = false;
            walk = null;
            prompt(null);
            busy(false);
            return;
        }
        watchPredicted(host);
        boolean held = ActionSource.Holder.get().state(getInAction.ref()).value().x() != 0f;
        if (held && !keyHeld) {
            if (walk != null) {
                // the key again on the way to the door: not getting in after all
                walk = null;
            } else if (!walkUp(host)) {
                ask(host);
            }
        }
        keyHeld = held;
        if (walk != null) {
            walkOn(host);
        }
        boolean busy = isGettingInOrOut() || walk != null;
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
        // on the way in or out the montage has the arms, and there is no driving yet or any more
        if (seat != null && SeatTransitionComponent.isOnTheWay(host)) {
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
     * on the way in or out, the busy context.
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
        keyHeld = false;
        predicted = null;
        walk = null;
    }

    private void hands(Entity host, @Nullable SeatComponent seat) {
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
        ESObject left = seat == null ? null : seat.getLeftHand();
        ESObject right = seat == null ? null : seat.getRightHand();
        boolean holding = left != null && right != null;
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
