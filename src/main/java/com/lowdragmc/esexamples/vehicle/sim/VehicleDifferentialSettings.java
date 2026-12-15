package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * Which wheels the engine drives and, for all-wheel drive, how its torque is split front to rear.
 *
 * @implNote Unreal {@code FVehicleDifferentialConfig} (defaults ChaosWheeledVehicleMovementComponent.h:206-210).
 */
public class VehicleDifferentialSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleDifferentialSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_differential", VehicleDifferentialSettings.class, VehicleDifferentialSettings::new);

    @Configurable(name = "es_examples_vehicle.differential.type", tips = "es_examples_vehicle.differential.type.tips")
    public DifferentialType differentialType = DifferentialType.REAR_WHEEL_DRIVE;

    /** Share of the torque going to the rear axle under all-wheel drive. */
    @Configurable(name = "es_examples_vehicle.differential.front_rear_split",
            tips = "es_examples_vehicle.differential.front_rear_split.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float frontRearSplit = 0.5f;

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.differential";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleDifferentialSettings from) {
            differentialType = from.differentialType;
            frontRearSplit = from.frontRearSplit;
        }
    }
}
