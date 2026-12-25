package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveIntentBuilder;
import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.control.PlayerInputComponent;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.input.ActionInstance;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.esexamples.vehicle.riding.SeatComponent;
import com.lowdragmc.esexamples.vehicle.riding.Seats;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.util.Mth;

/**
 * A car's controls: the driver's keys, read as the pedals, the wheel and the gear lever, and sent with each request as
 * a {@link VehicleIntent}. Everything a player input component does besides — the driver's view as the car's control
 * rotation, the prefab's own Input Action scripts — it still does.
 *
 * <p>The levels are held between ticks, as a car's controls are: a setter called once keeps the pedal down until it is
 * called again. A key moves them when it changes, so a script that set the throttle is not overruled by a key nobody
 * touched.
 *
 * @implNote Unreal's vehicle template binds its input actions to {@code SetThrottleInput} and the rest in the pawn's
 * own code; this is that binding as a component, with the setters kept for whoever binds them differently. The held
 * levels are Unreal's {@code RawThrottleInput} and siblings, which keep their value until set again.
 */
@ScriptClass(category = "es_examples_vehicle.vehicle")
public class VehicleInputComponent extends PlayerInputComponent {

    public static final String TYPE = "es_examples_vehicle:vehicle_input";

    private static final String INPUT = "file(./ldlib2/assets/es_examples_vehicle/input/";

    public static ESComponentType declare() {
        return PlayerInputComponent.declare(TYPE, VehicleInputComponent::new);
    }

    @Configurable(name = "es_examples_vehicle.vehicle_input.throttle", tips = "es_examples_vehicle.vehicle_input.throttle.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef throttleAction = AssetRef.of(INPUT + "throttle.es_input_action.nbt)");

    @Configurable(name = "es_examples_vehicle.vehicle_input.brake", tips = "es_examples_vehicle.vehicle_input.brake.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef brakeAction = AssetRef.of(INPUT + "brake.es_input_action.nbt)");

    @Configurable(name = "es_examples_vehicle.vehicle_input.steering", tips = "es_examples_vehicle.vehicle_input.steering.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef steeringAction = AssetRef.of(INPUT + "steering.es_input_action.nbt)");

    @Configurable(name = "es_examples_vehicle.vehicle_input.handbrake", tips = "es_examples_vehicle.vehicle_input.handbrake.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef handbrakeAction = AssetRef.of(INPUT + "handbrake.es_input_action.nbt)");

    @Configurable(name = "es_examples_vehicle.vehicle_input.nitro", tips = "es_examples_vehicle.vehicle_input.nitro.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef nitroAction = AssetRef.of(INPUT + "nitro.es_input_action.nbt)");

    @Configurable(name = "es_examples_vehicle.vehicle_input.gear_up", tips = "es_examples_vehicle.vehicle_input.gear.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef gearUpAction = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.vehicle_input.gear_down", tips = "es_examples_vehicle.vehicle_input.gear.tips")
    @ESAssetRef(ESAssetKinds.INPUT_ACTION_ID)
    private AssetRef gearDownAction = AssetRef.EMPTY;

    /**
     * Parked while nobody sits in its driver's seat, so an empty car is not pushed away; let go the moment somebody sits
     * there — anybody, a mob too, which steers nothing. A body without a driver's seat is not parked by it, nor one worn
     * as somebody's body, which they drive.
     */
    @Configurable(
            name = "es_examples_vehicle.vehicle_input.park_without_driver",
            tips = "es_examples_vehicle.vehicle_input.park_without_driver.tips")
    private boolean parkWithoutDriver = true;

    // the held levels
    private transient float throttle;
    private transient float brake;
    private transient float steering;
    private transient float pitch;
    private transient float roll;
    private transient float yaw;
    private transient boolean handbrake;
    private transient boolean nitro;
    private transient boolean gearUp;
    private transient boolean gearDown;
    private transient boolean parked;
    /** Asked for once, then forgotten. */
    private transient int targetGear = VehicleIntent.NO_GEAR;

    // what each key last read, so a key moves its level only when it changes
    private transient float throttleKey;
    private transient float brakeKey;
    private transient float steeringKey;
    private transient boolean handbrakeKey;
    private transient boolean nitroKey;
    private transient boolean gearUpKey;
    private transient boolean gearDownKey;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void onProduceInput(int simTick, MoveIntentBuilder out) {
        super.onProduceInput(simTick, out);
        readKeys();
        // the driver's view steers the camera and is what a look-led car would turn toward; stated every tick, as the
        // base component does when a script listens
        out.look(controlYaw(), controlPitch());
        out.set(VehicleIntent.THROTTLE, throttle);
        out.set(VehicleIntent.NITRO, nitro);
        out.set(VehicleIntent.BRAKE, brake);
        out.set(VehicleIntent.STEERING, steering);
        out.set(VehicleIntent.PITCH, pitch);
        out.set(VehicleIntent.ROLL, roll);
        out.set(VehicleIntent.YAW, yaw);
        out.set(VehicleIntent.HANDBRAKE, handbrake);
        out.set(VehicleIntent.GEAR_UP, gearUp);
        out.set(VehicleIntent.GEAR_DOWN, gearDown);
        out.set(VehicleIntent.PARKED, isParked());
        if (targetGear != VehicleIntent.NO_GEAR) {
            out.block(VehicleIntent.TYPE).targetGear = targetGear;
            targetGear = VehicleIntent.NO_GEAR;
        }
    }

    /** Off the driver's machine every action reads as nothing, and nothing changes. */
    private void readKeys() {
        float key = level(throttleAction);
        if (key != throttleKey) {
            throttleKey = key;
            throttle = Mth.clamp(key, 0f, 1f);
        }
        key = level(brakeAction);
        if (key != brakeKey) {
            brakeKey = key;
            brake = Mth.clamp(key, 0f, 1f);
        }
        key = level(steeringAction);
        if (key != steeringKey) {
            steeringKey = key;
            steering = Mth.clamp(key, -1f, 1f);
        }
        boolean held = level(handbrakeAction) != 0f;
        if (held != handbrakeKey) {
            handbrakeKey = held;
            handbrake = held;
        }
        held = level(nitroAction) != 0f;
        if (held != nitroKey) {
            nitroKey = held;
            nitro = held;
        }
        held = level(gearUpAction) != 0f;
        if (held != gearUpKey) {
            gearUpKey = held;
            gearUp = held;
        }
        held = level(gearDownAction) != 0f;
        if (held != gearDownKey) {
            gearDownKey = held;
            gearDown = held;
        }
    }

    /**
     * Whether nobody drives it: a car of its own whose driver's seat nobody sits in — a driver on the way in or out is
     * not in it. One worn as somebody's body (Play as Player wears it on the player) is driven by them, its seat empty
     * or not.
     */
    private boolean nobodyDrives() {
        if (!(hostEntity() instanceof StudioEntity car)) {
            return false;
        }
        SeatComponent seat = Seats.driverSeat(car);
        return seat != null && !seat.isOccupied();
    }

    private float level(AssetRef action) {
        if (action.isEmpty()) {
            return 0f;
        }
        ActionInstance instance = action(action.ref());
        return instance == null ? 0f : instance.value().x();
    }

    // ---- the setters, for whoever binds the controls their own way

    /** Holds the accelerator at {@code value}, 0 to 1, until set again. On the driver's machine. */
    @ScriptCallable(keywords = {"accelerator", "gas", "drive"})
    public void setThrottleInput(float value) {
        throttle = Mth.clamp(value, 0f, 1f);
    }

    /** Holds the brake at {@code value}, 0 to 1, until set again. */
    @ScriptCallable(keywords = {"brake", "stop", "reverse"})
    public void setBrakeInput(float value) {
        brake = Mth.clamp(value, 0f, 1f);
    }

    /** Holds the wheel at {@code value}, −1 (left) to 1 (right), until set again. */
    @ScriptCallable(keywords = {"steer", "turn", "wheel"})
    public void setSteeringInput(float value) {
        steering = Mth.clamp(value, -1f, 1f);
    }

    /** Holds the handbrake on or off until set again. */
    @ScriptCallable(keywords = {"handbrake", "drift"})
    public void setHandbrakeInput(boolean on) {
        handbrake = on;
    }

    /** Holds the nitro on or off until set again: it burns while the accelerator is down too and some of it is left. */
    @ScriptCallable(keywords = {"nitro", "boost", "nos"})
    public void setNitroInput(boolean on) {
        nitro = on;
    }

    /** Nose up or down, −1 to 1, held. */
    @ScriptCallable(keywords = {"pitch", "flip"})
    public void setPitchInput(float value) {
        pitch = Mth.clamp(value, -1f, 1f);
    }

    /** Roll, −1 to 1, held. */
    @ScriptCallable(keywords = {"roll", "flip"})
    public void setRollInput(float value) {
        roll = Mth.clamp(value, -1f, 1f);
    }

    /** Turn about up, −1 to 1, held. */
    @ScriptCallable(keywords = {"yaw", "spin"})
    public void setYawInput(float value) {
        yaw = Mth.clamp(value, -1f, 1f);
    }

    /** The gear-up lever: held while true; the car shifts as it goes down. */
    @ScriptCallable(keywords = {"gear", "shift up"})
    public void setChangeUpInput(boolean held) {
        gearUp = held;
    }

    /** The gear-down lever, as {@link #setChangeUpInput}. */
    @ScriptCallable(keywords = {"gear", "shift down"})
    public void setChangeDownInput(boolean held) {
        gearDown = held;
    }

    /** Puts the car in {@code gear}: negative for reverse, 0 for neutral. Asked once. */
    @ScriptCallable(keywords = {"gear", "shift"})
    public void setTargetGear(int gear) {
        targetGear = Mth.clamp(gear, -VehicleIntent.MAX_GEAR, VehicleIntent.MAX_GEAR);
    }

    /** Parked: the handbrake on, whatever else is held. */
    @ScriptCallable(keywords = {"park", "handbrake"})
    public void setParked(boolean on) {
        parked = on;
    }

    /** Whether the car is parked while its driver's seat is empty: off to drive it from a script with nobody in it. */
    @ScriptCallable(keywords = {"park", "handbrake", "driver"})
    public void setParkWithoutDriver(boolean on) {
        parkWithoutDriver = on;
    }

    /** Whether this asks for the car to be parked: told so, or nobody drives it and it parks then. */
    @ScriptCallable(
            pure = true,
            keywords = {"park", "handbrake"})
    public boolean isParked() {
        return parked || parkWithoutDriver && nobodyDrives();
    }
}
