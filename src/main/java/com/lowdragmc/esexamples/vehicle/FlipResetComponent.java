package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Puts a car that has ended up on its roof or its side back on its wheels: looked at every few seconds, and reset when
 * it is found over twice running, so a car rolling over and landing right is left alone. The driver can also ask for
 * it with a key.
 *
 * <p>The server decides; the reset is a {@link VehicleResetEffect}, which a predicting driver hears as a correction.
 *
 * @implNote Unreal's vehicle template: {@code FlippedCheck} on a looping timer of {@code FlipCheckTime} (3 s), the
 * mesh's up against world up below {@code FlipCheckMinDot} (-0.2) on two checks in a row, and the Reset Vehicle input
 * action, both calling {@code DoResetVehicle} (half a metre up, yaw kept).
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class FlipResetComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:flip_reset";

    private static final String RESET = "reset";

    @Configurable(name = "es_examples_vehicle.flip_reset.interval", tips = "es_examples_vehicle.flip_reset.interval.tips")
    @ConfigNumber(range = {0.25f, 60f})
    public float checkInterval = 3f;

    @Configurable(name = "es_examples_vehicle.flip_reset.min_up", tips = "es_examples_vehicle.flip_reset.min_up.tips")
    @ConfigNumber(range = {-1f, 1f})
    public float flippedBelow = -0.2f;

    @Configurable(name = "es_examples_vehicle.flip_reset.lift", tips = "es_examples_vehicle.flip_reset.lift.tips")
    @ConfigNumber(range = {0f, 8f})
    public float lift = 0.5f;

    @Configurable(name = "es_examples_vehicle.flip_reset.action", tips = "es_examples_vehicle.flip_reset.action.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef resetAction = AssetRef.EMPTY;

    private transient float sinceCheck;
    private transient boolean flippedLastCheck;
    private transient boolean keyHeld;

    @Override
    public String type() {
        return TYPE;
    }

    public AssetRef resetAction() {
        return resetAction;
    }

    public void setResetAction(AssetRef action) {
        resetAction = action == null ? AssetRef.EMPTY : action;
    }

    @Override
    protected void defineRpcs(ESRpcSchema.Builder<ESComponent> builder) {
        super.defineRpcs(builder);
        builder.as(FlipResetComponent.class)
                .server(
                        RESET,
                        RpcArgs.NONE,
                        (self, args, call) -> self.resetVehicle(),
                        // the driver's, nobody else's: a passenger's key is not theirs to press
                        (self, args, call) -> call.sender() instanceof Entity sender
                                && self.hostEntity() != null
                                && self.hostEntity().getControllingPassenger() == sender);
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null) {
            return;
        }
        if (host.level().isClientSide) {
            readKey(host);
            return;
        }
        sinceCheck += deltaSeconds;
        if (sinceCheck < checkInterval) {
            return;
        }
        sinceCheck = 0f;
        if (isFlipped()) {
            if (flippedLastCheck) {
                resetVehicle();
            }
            flippedLastCheck = true;
        } else {
            flippedLastCheck = false;
        }
    }

    /** On the driver's machine: the key pressed asks the server, once a press. */
    private void readKey(Entity host) {
        if (resetAction.isEmpty() || !ESEntityRuntime.isLocallyControlled(host)) {
            keyHeld = false;
            return;
        }
        var input = ESEntityRuntime.find(host, VehicleInputComponent.class);
        var action = input == null ? null : input.action(resetAction.ref());
        boolean held = action != null && action.value().x() != 0f;
        if (held && !keyHeld) {
            rpc(RESET);
        }
        keyHeld = held;
    }

    /** Whether the car's up points further down than {@link #flippedBelow} allows. */
    @ScriptCallable(pure = true, keywords = {"upside down", "rolled over", "overturned"})
    public boolean isFlipped() {
        Entity host = hostEntity();
        if (host == null || !(ESEntityRuntime.mover(host) instanceof VehicleMovementComponent mover)) {
            return false;
        }
        MoveState state = mover.state();
        Vector3f up = Orientation.toQuaternion(state.yaw, state.pitch, state.roll, new Quaternionf())
                .transform(new Vector3f(0f, 1f, 0f));
        return up.y < flippedBelow;
    }

    /**
     * Puts the car on its wheels where it is, {@link #lift} higher, facing the way it faced, still. On the server; a
     * client's call asks the server, and only the driver's is heard.
     */
    @ScriptCallable(keywords = {"flip", "upright", "unstuck", "respawn"})
    public void resetVehicle() {
        Entity host = hostEntity();
        if (host == null) {
            return;
        }
        if (host.level().isClientSide) {
            rpc(RESET);
            return;
        }
        if (ESEntityRuntime.mover(host) instanceof VehicleMovementComponent mover) {
            mover.queueInstantEffect(VehicleResetEffect.to(host.getX(), host.getY() + lift, host.getZ()));
            flippedLastCheck = false;
        }
    }
}
