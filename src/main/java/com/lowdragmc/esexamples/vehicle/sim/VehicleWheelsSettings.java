package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigList;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import com.lowdragmc.lowdraglib2.configurator.ui.Configurator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The car's wheels, in order: wheel 0 is the first row. A bundle of its own so a car's wheels are authored, saved and
 * copied as its other numbers are.
 *
 * @implNote Unreal's {@code WheelSetups} array on {@code UChaosWheeledVehicleMovementComponent}, each entry a wheel
 *     class and a bone. A wheel here carries its numbers itself and its resting position in the car's frame.
 */
public class VehicleWheelsSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleWheelsSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_wheels", VehicleWheelsSettings.class, VehicleWheelsSettings::new);

    @Configurable(name = "es_examples_vehicle.wheels.list", tips = "es_examples_vehicle.wheels.list.tips",
            collapse = false)
    @ConfigList(configuratorMethod = "wheelRow", addDefaultMethod = "newWheel")
    public List<WheelSetup> wheels = new ArrayList<>();

    private Configurator wheelRow(Supplier<WheelSetup> getter, Consumer<WheelSetup> setter) {
        return SetupRows.row("es_examples_vehicle.wheel", getter);
    }

    /** A copy of the last wheel, so the second of a pair starts with the first's tuning; the defaults for the first. */
    private WheelSetup newWheel() {
        return wheels.isEmpty() ? new WheelSetup() : wheels.get(wheels.size() - 1).copy();
    }

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.wheels";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleWheelsSettings from) {
            WheelSetup.copyList(wheels, from.wheels);
        }
    }
}
