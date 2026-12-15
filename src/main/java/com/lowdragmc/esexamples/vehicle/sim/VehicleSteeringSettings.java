package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.curve.RichCurve;
import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * How the steering input turns the wheels and how much of it is left at speed.
 *
 * @implNote Unreal {@code FVehicleSteeringConfig} (defaults ChaosWheeledVehicleMovementComponent.h:472-487). Its
 *     default speed curve is keyed in MPH (0, 20, 60, 120); the keys here are the same speeds in m/s.
 */
public class VehicleSteeringSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleSteeringSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_steering", VehicleSteeringSettings.class, VehicleSteeringSettings::new);

    @Configurable(name = "es_examples_vehicle.steering.type", tips = "es_examples_vehicle.steering.type.tips")
    public SteeringType steeringType = SteeringType.ANGLE_RATIO;

    @Configurable(name = "es_examples_vehicle.steering.angle_ratio",
            tips = "es_examples_vehicle.steering.angle_ratio.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float angleRatio = 0.7f;

    /** Forward speed in m/s to the share of steering available; scaled so its peak is 1. */
    @Configurable(name = "es_examples_vehicle.steering.speed_curve",
            tips = "es_examples_vehicle.steering.speed_curve.tips")
    public RichCurve steeringCurve = Curves.of(0f, 1f, 8.9408f, 0.8f, 26.8224f, 0.4f, 53.6448f, 0.3f);

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.steering";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleSteeringSettings from) {
            steeringType = from.steeringType;
            angleRatio = from.angleRatio;
            steeringCurve.set(from.steeringCurve);
        }
    }
}
