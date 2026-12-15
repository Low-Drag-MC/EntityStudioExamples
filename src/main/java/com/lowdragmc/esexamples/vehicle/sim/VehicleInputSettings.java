package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * How the driver's keys become the inputs the car simulates: reversing with the brake key, the brake held when idle,
 * and how fast each input follows its key.
 *
 * @implNote Unreal's vehicle-input properties of {@code UChaosVehicleMovementComponent} (defaults
 *     ChaosVehicleMovementComponent.cpp:604-648). {@code bThrottleAsBrake} is never set in that constructor; as an
 *     uninitialised bitfield of a zeroed object it is false. {@code bRequiresControllerForInputs} is not here: who
 *     drives is decided by whoever feeds {@link RawInputs}.
 */
public class VehicleInputSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleInputSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_input", VehicleInputSettings.class, VehicleInputSettings::new);

    @Configurable(name = "es_examples_vehicle.input.reverse_as_brake",
            tips = "es_examples_vehicle.input.reverse_as_brake.tips")
    public boolean reverseAsBrake = true;

    @Configurable(name = "es_examples_vehicle.input.throttle_as_brake",
            tips = "es_examples_vehicle.input.throttle_as_brake.tips")
    public boolean throttleAsBrake = false;

    @Configurable(name = "es_examples_vehicle.input.idle_brake_input",
            tips = "es_examples_vehicle.input.idle_brake_input.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float idleBrakeInput = 0f;

    @Configurable(name = "es_examples_vehicle.input.stop_threshold",
            tips = "es_examples_vehicle.input.stop_threshold.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    public float stopThreshold = 0.1f;

    @Configurable(name = "es_examples_vehicle.input.wrong_direction_threshold",
            tips = "es_examples_vehicle.input.wrong_direction_threshold.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    public float wrongDirectionThreshold = 1f;

    @Configurable(name = "es_examples_vehicle.input.throttle_rate",
            tips = "es_examples_vehicle.input.throttle_rate.tips", subConfigurable = true)
    public final InputRate throttleRate = new InputRate(6f, 10f, InputCurve.LINEAR);

    @Configurable(name = "es_examples_vehicle.input.brake_rate", tips = "es_examples_vehicle.input.brake_rate.tips",
            subConfigurable = true)
    public final InputRate brakeRate = new InputRate(6f, 10f, InputCurve.LINEAR);

    @Configurable(name = "es_examples_vehicle.input.steering_rate",
            tips = "es_examples_vehicle.input.steering_rate.tips", subConfigurable = true)
    public final InputRate steeringRate = new InputRate(2.5f, 5f, InputCurve.SQUARED);

    @Configurable(name = "es_examples_vehicle.input.handbrake_rate",
            tips = "es_examples_vehicle.input.handbrake_rate.tips", subConfigurable = true)
    public final InputRate handbrakeRate = new InputRate(12f, 12f, InputCurve.LINEAR);

    @Configurable(name = "es_examples_vehicle.input.pitch_rate", tips = "es_examples_vehicle.input.pitch_rate.tips",
            subConfigurable = true)
    public final InputRate pitchRate = new InputRate(6f, 10f, InputCurve.LINEAR);

    @Configurable(name = "es_examples_vehicle.input.roll_rate", tips = "es_examples_vehicle.input.roll_rate.tips",
            subConfigurable = true)
    public final InputRate rollRate = new InputRate(6f, 10f, InputCurve.LINEAR);

    @Configurable(name = "es_examples_vehicle.input.yaw_rate", tips = "es_examples_vehicle.input.yaw_rate.tips",
            subConfigurable = true)
    public final InputRate yawRate = new InputRate(6f, 10f, InputCurve.LINEAR);

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.input";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleInputSettings from) {
            reverseAsBrake = from.reverseAsBrake;
            throttleAsBrake = from.throttleAsBrake;
            idleBrakeInput = from.idleBrakeInput;
            stopThreshold = from.stopThreshold;
            wrongDirectionThreshold = from.wrongDirectionThreshold;
            throttleRate.copyFrom(from.throttleRate);
            brakeRate.copyFrom(from.brakeRate);
            steeringRate.copyFrom(from.steeringRate);
            handbrakeRate.copyFrom(from.handbrakeRate);
            pitchRate.copyFrom(from.pitchRate);
            rollRate.copyFrom(from.rollRate);
            yawRate.copyFrom(from.yawRate);
        }
    }
}
