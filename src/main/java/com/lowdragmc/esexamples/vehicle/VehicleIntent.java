package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.MoveInputField;
import com.lowdragmc.entitystudio.core.movement.MoveIntent;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlock;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlocks;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import net.minecraft.util.Mth;

/**
 * What a car's driver asks for this tick: the pedals, the wheel, the handbrake, the gear lever. The raw levels, as the
 * keys or a script left them; how fast the car's own controls follow them is the car's state
 * ({@link VehicleMoveBlock}), so a replay reaches the same pedal positions from the same requests.
 *
 * @implNote Unreal's raw inputs on {@code UChaosVehicleMovementComponent} ({@code SetThrottleInput},
 * {@code SetBrakeInput}, {@code SetSteeringInput}, {@code SetHandbrakeInput}, {@code SetPitchInput},
 * {@code SetRollInput}, {@code SetYawInput}, {@code SetChangeUpInput}, {@code SetChangeDownInput},
 * {@code SetTargetGear}, {@code SetParked}). Unreal sends the rate-limited values and the current gear to the server
 * ({@code ServerUpdateState}) and takes the client's word for them; here the request carries what was asked and both
 * ends work out the rest, as every other mover's request does.
 */
public final class VehicleIntent implements MoveIntentBlock {

    /** {@link #targetGear} asking for nothing. */
    public static final int NO_GEAR = Integer.MIN_VALUE;

    /** Further than any gearbox goes; a request past it came off a wire it should not have. */
    public static final int MAX_GEAR = 32;

    public static final ESStateSchema<VehicleIntent> SCHEMA = ESStateSchema.<VehicleIntent>builder()
            .f32("throttle", ESStateField.NET, b -> b.throttle, (b, v) -> b.throttle = v)
            .f32("brake", ESStateField.NET, b -> b.brake, (b, v) -> b.brake = v)
            .f32("steering", ESStateField.NET, b -> b.steering, (b, v) -> b.steering = v)
            .f32("pitch", ESStateField.NET, b -> b.pitch, (b, v) -> b.pitch = v)
            .f32("roll", ESStateField.NET, b -> b.roll, (b, v) -> b.roll = v)
            .f32("yaw", ESStateField.NET, b -> b.yaw, (b, v) -> b.yaw = v)
            .bool("handbrake", ESStateField.NET, b -> b.handbrake, (b, v) -> b.handbrake = v)
            .bool("nitro", ESStateField.NET, b -> b.nitro, (b, v) -> b.nitro = v)
            .bool("gearUp", ESStateField.NET, b -> b.gearUp, (b, v) -> b.gearUp = v)
            .bool("gearDown", ESStateField.NET, b -> b.gearDown, (b, v) -> b.gearDown = v)
            .bool("parked", ESStateField.NET, b -> b.parked, (b, v) -> b.parked = v)
            // shifted so "nothing" is one byte rather than five
            .varInt(
                    "targetGear",
                    ESStateField.NET,
                    b -> b.targetGear == NO_GEAR ? 0 : b.targetGear + MAX_GEAR + 1,
                    (b, v) -> b.targetGear = v == 0 ? NO_GEAR : v - MAX_GEAR - 1)
            .build();

    public static final MoveIntentBlockType<VehicleIntent> TYPE =
            MoveIntentBlocks.register("es_examples_vehicle:vehicle", VehicleIntent::new, SCHEMA);

    /** The accelerator, 0 to 1. */
    public static final MoveInputField THROTTLE = level("throttle", 0f, 1f, b -> b.throttle, (b, v) -> b.throttle = v);
    /** The brake pedal, 0 to 1; with the car's Reverse As Brake on, also reverse once the car has stopped. */
    public static final MoveInputField BRAKE = level("brake", 0f, 1f, b -> b.brake, (b, v) -> b.brake = v);
    /** The wheel, −1 (full left) to 1 (full right). */
    public static final MoveInputField STEERING =
            level("steering", -1f, 1f, b -> b.steering, (b, v) -> b.steering = v);
    /** Nose up or down, −1 to 1, for the car's own rotation control (in the air, a flip back over). */
    public static final MoveInputField PITCH = level("pitch", -1f, 1f, b -> b.pitch, (b, v) -> b.pitch = v);
    /** Roll left or right, −1 to 1, as {@link #PITCH}. */
    public static final MoveInputField ROLL = level("roll", -1f, 1f, b -> b.roll, (b, v) -> b.roll = v);
    /** Turn left or right about up, −1 to 1, as {@link #PITCH}. */
    public static final MoveInputField YAW = level("yaw", -1f, 1f, b -> b.yaw, (b, v) -> b.yaw = v);
    /** The handbrake, held. */
    public static final MoveInputField HANDBRAKE =
            MoveInputField.button(TYPE, "handbrake", b -> b.handbrake, (b, v) -> b.handbrake = v);
    /** The nitro, held. */
    public static final MoveInputField NITRO =
            MoveInputField.button(TYPE, "nitro", b -> b.nitro, (b, v) -> b.nitro = v);
    /** Up a gear, as it goes down. */
    public static final MoveInputField GEAR_UP =
            MoveInputField.button(TYPE, "gear_up", b -> b.gearUp, (b, v) -> b.gearUp = v);
    /** Down a gear, as it goes down. */
    public static final MoveInputField GEAR_DOWN =
            MoveInputField.button(TYPE, "gear_down", b -> b.gearDown, (b, v) -> b.gearDown = v);
    /** Parked: the handbrake on, whatever else is pressed. */
    public static final MoveInputField PARKED =
            MoveInputField.button(TYPE, "parked", b -> b.parked, (b, v) -> b.parked = v);

    public float throttle;
    public float brake;
    public float steering;
    public float pitch;
    public float roll;
    public float yaw;
    public boolean handbrake;
    public boolean nitro;
    public boolean gearUp;
    public boolean gearDown;
    public boolean parked;
    /** A gear to go to, negative for reverse, 0 for neutral, or {@link #NO_GEAR}. */
    public int targetGear = NO_GEAR;

    /** This request's slice, or the shared defaults when it carries none; read only. */
    public static VehicleIntent of(MoveIntent intent) {
        VehicleIntent block = intent.peek(TYPE);
        return block == null ? TYPE.defaults() : block;
    }

    private static MoveInputField level(
            String id,
            float min,
            float max,
            java.util.function.Function<VehicleIntent, Float> get,
            java.util.function.BiConsumer<VehicleIntent, Float> set) {
        return MoveInputField.value(
                TYPE, id, MoveInputField.ValueType.FLOAT, 0f, get, (b, v) -> set.accept(b, Mth.clamp(v, min, max)));
    }

    @Override
    public void copyFrom(MoveIntentBlock other) {
        VehicleIntent from = (VehicleIntent) other;
        throttle = from.throttle;
        brake = from.brake;
        steering = from.steering;
        pitch = from.pitch;
        roll = from.roll;
        yaw = from.yaw;
        handbrake = from.handbrake;
        nitro = from.nitro;
        gearUp = from.gearUp;
        gearDown = from.gearDown;
        parked = from.parked;
        targetGear = from.targetGear;
    }

    @Override
    public boolean matches(MoveIntentBlock other) {
        return other instanceof VehicleIntent b
                && Float.compare(throttle, b.throttle) == 0
                && Float.compare(brake, b.brake) == 0
                && Float.compare(steering, b.steering) == 0
                && Float.compare(pitch, b.pitch) == 0
                && Float.compare(roll, b.roll) == 0
                && Float.compare(yaw, b.yaw) == 0
                && handbrake == b.handbrake
                && nitro == b.nitro
                && gearUp == b.gearUp
                && gearDown == b.gearDown
                && parked == b.parked
                && targetGear == b.targetGear;
    }

    @Override
    public void reset() {
        throttle = 0f;
        brake = 0f;
        steering = 0f;
        pitch = 0f;
        roll = 0f;
        yaw = 0f;
        handbrake = false;
        nitro = false;
        gearUp = false;
        gearDown = false;
        parked = false;
        targetGear = NO_GEAR;
    }

    @Override
    public void sanitise() {
        throttle = clampOrZero(throttle, 0f, 1f);
        brake = clampOrZero(brake, 0f, 1f);
        steering = clampOrZero(steering, -1f, 1f);
        pitch = clampOrZero(pitch, -1f, 1f);
        roll = clampOrZero(roll, -1f, 1f);
        yaw = clampOrZero(yaw, -1f, 1f);
        if (targetGear != NO_GEAR) {
            targetGear = Mth.clamp(targetGear, -MAX_GEAR, MAX_GEAR);
        }
    }

    private static float clampOrZero(float value, float min, float max) {
        return Float.isFinite(value) ? Mth.clamp(value, min, max) : 0f;
    }
}
