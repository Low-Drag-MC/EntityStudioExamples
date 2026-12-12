package com.lowdragmc.esexamples.riding;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.ActionSource;
import com.lowdragmc.entitystudio.runtime.prefab.AnimLayerOverlayComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.esexamples.vehicle.VehicleMovementComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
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

    @Configurable(name = "es_examples.driver.action", tips = "es_examples.driver.action.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef getInAction = AssetRef.EMPTY;

    @Configurable(name = "es_examples.driver.reach", tips = "es_examples.driver.reach.tips")
    @ConfigNumber(range = {0f, 16f})
    public float reach = 4f;

    private transient boolean keyHeld;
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
                        RpcArgs.NONE,
                        (self, args, call) -> self.getInOrOut(),
                        // a player's own key, nobody else's
                        (self, args, call) -> call.sender() != null && call.sender() == self.hostEntity());
    }

    // ---- getting in and out

    /**
     * Gets out of what the wearer rides, or in: by the entry they stand at ({@link Seats#entryFor}), into the seat it
     * gives; else, into the nearest body in reach that has seats and no entry. The server's to do; a client's call
     * asks it.
     *
     * @return on the server, whether the wearer got in or out; on a client, whether it asked
     */
    @ScriptCallable(keywords = {"enter", "exit", "vehicle", "seat"})
    public boolean getInOrOut() {
        Entity host = hostEntity();
        if (host == null) {
            return false;
        }
        if (host.level().isClientSide) {
            rpc(GET_IN_OR_OUT);
            return true;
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

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide) {
            return;
        }
        if (getInAction.isEmpty() || !ESEntityRuntime.isLocallyControlled(host)) {
            keyHeld = false;
            prompt(null);
            return;
        }
        boolean held = ActionSource.Holder.get().state(getInAction.ref()).value().x() != 0f;
        if (held && !keyHeld) {
            rpc(GET_IN_OR_OUT);
        }
        keyHeld = held;
        prompt(Seats.entryFor(host));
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
        hands(host, seat);
        Entity body = host.getVehicle();
        dashboard(
                seat != null && seat.driver && body != null
                                && ESEntityRuntime.mover(body) instanceof VehicleMovementComponent mover
                        ? mover
                        : null);
    }

    /** Switched off while driving, the dashboard goes and the hands let go, as when getting out; on foot, the prompt. */
    @Override
    public void onDisable() {
        Entity host = hostEntity();
        if (host != null && host.level().isClientSide) {
            hands(host, null);
            dashboard(null);
            prompt(null);
        }
        keyHeld = false;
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
}
