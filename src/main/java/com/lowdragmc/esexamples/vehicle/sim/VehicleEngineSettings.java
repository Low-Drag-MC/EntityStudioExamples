package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.curve.RichCurve;
import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * The engine: its torque curve, rev range, engine braking and how quickly it revs when out of gear.
 *
 * @implNote Unreal {@code FVehicleEngineConfig} (defaults ChaosWheeledVehicleMovementComponent.h:266-273). Unreal's
 *     default torque curve is empty, and an empty curve switches the whole engine, gearbox and differential off
 *     (ChaosWheeledVehicleMovementComponent.cpp:1539-1550); the same holds here, so a car needs a curve to drive.
 */
public class VehicleEngineSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleEngineSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_engine", VehicleEngineSettings.class, VehicleEngineSettings::new);

    /** RPM to torque; only its shape matters, the peak is scaled to {@link #maxTorque}. */
    @Configurable(name = "es_examples_vehicle.engine.torque_curve",
            tips = "es_examples_vehicle.engine.torque_curve.tips")
    public RichCurve torqueCurve = new RichCurve();

    @Configurable(name = "es_examples_vehicle.engine.max_torque", tips = "es_examples_vehicle.engine.max_torque.tips")
    @ConfigNumber(range = {0, 1000000}, wheel = 10)
    public float maxTorque = 300f;

    @Configurable(name = "es_examples_vehicle.engine.max_rpm", tips = "es_examples_vehicle.engine.max_rpm.tips")
    @ConfigNumber(range = {0, 100000}, wheel = 100)
    public float maxRPM = 4500f;

    @Configurable(name = "es_examples_vehicle.engine.idle_rpm", tips = "es_examples_vehicle.engine.idle_rpm.tips")
    @ConfigNumber(range = {0, 100000}, wheel = 50)
    public float engineIdleRPM = 1200f;

    @Configurable(name = "es_examples_vehicle.engine.brake_effect",
            tips = "es_examples_vehicle.engine.brake_effect.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float engineBrakeEffect = 0.05f;

    @Configurable(name = "es_examples_vehicle.engine.rev_up_moi", tips = "es_examples_vehicle.engine.rev_up_moi.tips")
    @ConfigNumber(range = {0.01, 1000}, wheel = 0.5)
    public float engineRevUpMOI = 5f;

    @Configurable(name = "es_examples_vehicle.engine.rev_down_rate",
            tips = "es_examples_vehicle.engine.rev_down_rate.tips")
    @ConfigNumber(range = {0, 100000}, wheel = 10)
    public float engineRevDownRate = 600f;

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.engine";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleEngineSettings from) {
            torqueCurve.set(from.torqueCurve);
            maxTorque = from.maxTorque;
            maxRPM = from.maxRPM;
            engineIdleRPM = from.engineIdleRPM;
            engineBrakeEffect = from.engineBrakeEffect;
            engineRevUpMOI = from.engineRevUpMOI;
            engineRevDownRate = from.engineRevDownRate;
        }
    }
}
