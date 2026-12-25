package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/** The nitro: how hard it pushes, up to what speed, and how long a bottle lasts and takes to fill again. */
public class VehicleNitroSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleNitroSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_nitro", VehicleNitroSettings.class, VehicleNitroSettings::new);

    @Configurable(name = "es_examples_vehicle.nitro.enabled", tips = "es_examples_vehicle.nitro.enabled.tips")
    public boolean enabled = true;

    /** What it adds at full boost, m/s^2, whatever the car weighs. */
    @Configurable(name = "es_examples_vehicle.nitro.acceleration",
            tips = "es_examples_vehicle.nitro.acceleration.tips")
    @ConfigNumber(range = {0, 200}, wheel = 0.5)
    public float acceleration = 13.5f;

    /** The forward speed at which it no longer pushes, m/s; it fades over the last {@link NitroSim#FADE_SPEED}. */
    @Configurable(name = "es_examples_vehicle.nitro.top_speed", tips = "es_examples_vehicle.nitro.top_speed.tips")
    @ConfigNumber(range = {0, 200}, wheel = 1)
    public float topSpeed = 49f;

    @Configurable(name = "es_examples_vehicle.nitro.burn_seconds",
            tips = "es_examples_vehicle.nitro.burn_seconds.tips")
    @ConfigNumber(range = {0.1, 60}, wheel = 0.1)
    public float burnSeconds = 2.5f;

    @Configurable(name = "es_examples_vehicle.nitro.refill_seconds",
            tips = "es_examples_vehicle.nitro.refill_seconds.tips")
    @ConfigNumber(range = {0.1, 600}, wheel = 0.1)
    public float refillSeconds = 6.25f;

    /** How full it must be again, 0..1, before it burns once it has run dry. */
    @Configurable(name = "es_examples_vehicle.nitro.restart_charge",
            tips = "es_examples_vehicle.nitro.restart_charge.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float restartCharge = 0.22f;

    /** How far down the accelerator must be, 0..1. */
    @Configurable(name = "es_examples_vehicle.nitro.min_throttle",
            tips = "es_examples_vehicle.nitro.min_throttle.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float minThrottle = 0.45f;

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.nitro";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleNitroSettings from) {
            enabled = from.enabled;
            acceleration = from.acceleration;
            topSpeed = from.topSpeed;
            burnSeconds = from.burnSeconds;
            refillSeconds = from.refillSeconds;
            restartCharge = from.restartCharge;
            minThrottle = from.minThrottle;
        }
    }
}
