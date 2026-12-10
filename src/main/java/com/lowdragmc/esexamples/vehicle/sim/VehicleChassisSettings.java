package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import org.joml.Vector3f;

/**
 * The car's body: mass, size, air drag, when it may fall asleep, which systems run, and how high a step its wheels
 * climb.
 *
 * @implNote Unreal {@code UChaosVehicleMovementComponent} vehicle setup (defaults
 *     ChaosVehicleMovementComponent.cpp:601-649) and the system switches of
 *     {@code UChaosWheeledVehicleMovementComponent} (ChaosWheeledVehicleMovementComponent.cpp:1125-1141). Unreal
 *     takes the inertia and centre of mass from the body's collision shapes; here they come from a box of
 *     {@link #chassisWidth} x {@link #chassisHeight} x {@link #chassisLength} (see {@link VehicleMassProperties}), so
 *     {@link #chassisLength} is ours. So is {@link #maxClimb}, see {@link WheelProbe}, and the collision box, which
 *     stands in for the body's collision shapes where the body is moved without a physics engine.
 */
public class VehicleChassisSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleChassisSettings> TYPE = MovementSettingsTypes.register(
            "es_examples:vehicle_chassis", VehicleChassisSettings.class, VehicleChassisSettings::new);

    @Configurable(name = "es_examples.vehicle.chassis.mass", tips = "es_examples.vehicle.chassis.mass.tips")
    @ConfigNumber(range = {1, 1000000}, wheel = 10)
    public float mass = 1500f;

    @Configurable(name = "es_examples.vehicle.chassis.center_of_mass_override_enabled",
            tips = "es_examples.vehicle.chassis.center_of_mass_override_enabled.tips")
    public boolean centerOfMassOverrideEnabled = false;

    @Configurable(name = "es_examples.vehicle.chassis.center_of_mass_override",
            tips = "es_examples.vehicle.chassis.center_of_mass_override.tips")
    public Vector3f centerOfMassOverride = new Vector3f();

    /** Per body-local axis (x left, y up, z forward). */
    @Configurable(name = "es_examples.vehicle.chassis.inertia_tensor_scale",
            tips = "es_examples.vehicle.chassis.inertia_tensor_scale.tips")
    public Vector3f inertiaTensorScale = new Vector3f(1, 1, 1);

    @Configurable(name = "es_examples.vehicle.chassis.width", tips = "es_examples.vehicle.chassis.width.tips")
    @ConfigNumber(range = {0.01, 100}, wheel = 0.05)
    public float chassisWidth = 1.8f;

    @Configurable(name = "es_examples.vehicle.chassis.height", tips = "es_examples.vehicle.chassis.height.tips")
    @ConfigNumber(range = {0.01, 100}, wheel = 0.05)
    public float chassisHeight = 1.4f;

    @Configurable(name = "es_examples.vehicle.chassis.length", tips = "es_examples.vehicle.chassis.length.tips")
    @ConfigNumber(range = {0.01, 100}, wheel = 0.05)
    public float chassisLength = 4f;

    @Configurable(name = "es_examples.vehicle.chassis.drag_coefficient",
            tips = "es_examples.vehicle.chassis.drag_coefficient.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float dragCoefficient = 0.3f;

    @Configurable(name = "es_examples.vehicle.chassis.downforce_coefficient",
            tips = "es_examples.vehicle.chassis.downforce_coefficient.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float downforceCoefficient = 0.3f;

    @Configurable(name = "es_examples.vehicle.chassis.sleep_threshold",
            tips = "es_examples.vehicle.chassis.sleep_threshold.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float sleepThreshold = 0.1f;

    @Configurable(name = "es_examples.vehicle.chassis.sleep_slope_limit",
            tips = "es_examples.vehicle.chassis.sleep_slope_limit.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.01)
    public float sleepSlopeLimit = 0.866f;

    @Configurable(name = "es_examples.vehicle.chassis.suspension_enabled",
            tips = "es_examples.vehicle.chassis.suspension_enabled.tips")
    public boolean suspensionEnabled = true;

    @Configurable(name = "es_examples.vehicle.chassis.wheel_friction_enabled",
            tips = "es_examples.vehicle.chassis.wheel_friction_enabled.tips")
    public boolean wheelFrictionEnabled = true;

    @Configurable(name = "es_examples.vehicle.chassis.mechanical_sim_enabled",
            tips = "es_examples.vehicle.chassis.mechanical_sim_enabled.tips")
    public boolean mechanicalSimEnabled = true;

    @Configurable(name = "es_examples.vehicle.chassis.legacy_wheel_friction_position",
            tips = "es_examples.vehicle.chassis.legacy_wheel_friction_position.tips")
    public boolean legacyWheelFrictionPosition = false;

    @Configurable(name = "es_examples.vehicle.chassis.max_climb", tips = "es_examples.vehicle.chassis.max_climb.tips")
    @ConfigNumber(range = {0, 2}, wheel = 0.05)
    public float maxClimb = 0.5f;

    /**
     * The box the body collides as, from its origin in its own frame (x left, y up, z forward): one corner and the
     * other. Its bottom is no lower than {@link #maxClimb} above the ground, or the front of the body meets a step
     * before the wheels can climb it.
     */
    @Configurable(name = "es_examples.vehicle.chassis.collision_min",
            tips = "es_examples.vehicle.chassis.collision_min.tips")
    public Vector3f collisionMin = new Vector3f(-0.9f, 0.5f, -2f);

    @Configurable(name = "es_examples.vehicle.chassis.collision_max",
            tips = "es_examples.vehicle.chassis.collision_max.tips")
    public Vector3f collisionMax = new Vector3f(0.9f, 1.4f, 2f);

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples.vehicle.chassis";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleChassisSettings from) {
            mass = from.mass;
            centerOfMassOverrideEnabled = from.centerOfMassOverrideEnabled;
            centerOfMassOverride.set(from.centerOfMassOverride);
            inertiaTensorScale.set(from.inertiaTensorScale);
            chassisWidth = from.chassisWidth;
            chassisHeight = from.chassisHeight;
            chassisLength = from.chassisLength;
            dragCoefficient = from.dragCoefficient;
            downforceCoefficient = from.downforceCoefficient;
            sleepThreshold = from.sleepThreshold;
            sleepSlopeLimit = from.sleepSlopeLimit;
            suspensionEnabled = from.suspensionEnabled;
            wheelFrictionEnabled = from.wheelFrictionEnabled;
            mechanicalSimEnabled = from.mechanicalSimEnabled;
            legacyWheelFrictionPosition = from.legacyWheelFrictionPosition;
            maxClimb = from.maxClimb;
            collisionMin.set(from.collisionMin);
            collisionMax.set(from.collisionMax);
        }
    }
}
