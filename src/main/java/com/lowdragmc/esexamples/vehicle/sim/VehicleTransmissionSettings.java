package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;

/**
 * The gearbox: gear ratios, when an automatic box shifts, and how long a shift spends in neutral.
 *
 * @implNote Unreal {@code FVehicleTransmissionConfig} (defaults ChaosWheeledVehicleMovementComponent.h:364-382).
 *     {@code bUseAutoReverse} is left out: nothing in the simulation reads it.
 */
public class VehicleTransmissionSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleTransmissionSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_transmission", VehicleTransmissionSettings.class, VehicleTransmissionSettings::new);

    @Configurable(name = "es_examples_vehicle.transmission.automatic_gears",
            tips = "es_examples_vehicle.transmission.automatic_gears.tips")
    public boolean automaticGears = true;

    @Configurable(name = "es_examples_vehicle.transmission.final_ratio",
            tips = "es_examples_vehicle.transmission.final_ratio.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    public float finalRatio = 3.08f;

    @Configurable(name = "es_examples_vehicle.transmission.forward_gear_ratios",
            tips = "es_examples_vehicle.transmission.forward_gear_ratios.tips")
    public List<Float> forwardGearRatios = new ArrayList<>(List.of(2.85f, 2.02f, 1.35f, 1.0f));

    @Configurable(name = "es_examples_vehicle.transmission.reverse_gear_ratios",
            tips = "es_examples_vehicle.transmission.reverse_gear_ratios.tips")
    public List<Float> reverseGearRatios = new ArrayList<>(List.of(2.86f));

    @Configurable(name = "es_examples_vehicle.transmission.change_up_rpm",
            tips = "es_examples_vehicle.transmission.change_up_rpm.tips")
    @ConfigNumber(range = {0, 100000}, wheel = 100)
    public float changeUpRPM = 4500f;

    @Configurable(name = "es_examples_vehicle.transmission.change_down_rpm",
            tips = "es_examples_vehicle.transmission.change_down_rpm.tips")
    @ConfigNumber(range = {0, 100000}, wheel = 100)
    public float changeDownRPM = 2000f;

    @Configurable(name = "es_examples_vehicle.transmission.gear_change_time",
            tips = "es_examples_vehicle.transmission.gear_change_time.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.05)
    public float gearChangeTime = 0.4f;

    @Configurable(name = "es_examples_vehicle.transmission.efficiency",
            tips = "es_examples_vehicle.transmission.efficiency.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.01)
    public float transmissionEfficiency = 0.9f;

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.transmission";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleTransmissionSettings from) {
            automaticGears = from.automaticGears;
            finalRatio = from.finalRatio;
            if (forwardGearRatios != from.forwardGearRatios) {
                forwardGearRatios.clear();
                forwardGearRatios.addAll(from.forwardGearRatios);
            }
            if (reverseGearRatios != from.reverseGearRatios) {
                reverseGearRatios.clear();
                reverseGearRatios.addAll(from.reverseGearRatios);
            }
            changeUpRPM = from.changeUpRPM;
            changeDownRPM = from.changeDownRPM;
            gearChangeTime = from.gearChangeTime;
            transmissionEfficiency = from.transmissionEfficiency;
        }
    }
}
