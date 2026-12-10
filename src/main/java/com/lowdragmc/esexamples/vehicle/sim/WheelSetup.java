package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.curve.RichCurve;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.List;
import org.joml.Vector3f;

/**
 * One wheel: where it is, its tyre, brakes and suspension. Plain data, not a settings bundle; a vehicle holds a list.
 *
 * @implNote Unreal {@code UChaosVehicleWheel} (defaults ChaosVehicleWheel.cpp:19-53) plus the wheel's resting position.
 *     Every field the simulation reads is here; the ones Unreal declares but never simulates are left out: wheel width,
 *     spring preload (only the disabled constraint path reads it), the collision mesh, the trace type, and
 *     {@code bAutoAdjustCollisionSize}. {@link #lateralSlipGraphMultiplier} is the value Unreal only exposes through
 *     {@code SetWheelSlipGraphMultiplier} at runtime (WheelSystem.cpp:161).
 */
public final class WheelSetup {

    @Configurable(name = "es_examples.vehicle.wheel.name", tips = "es_examples.vehicle.wheel.name.tips")
    public String name = "";

    @Configurable(name = "es_examples.vehicle.wheel.rest_position",
            tips = "es_examples.vehicle.wheel.rest_position.tips")
    public Vector3f restPosition = new Vector3f();

    @Configurable(name = "es_examples.vehicle.wheel.axle_type", tips = "es_examples.vehicle.wheel.axle_type.tips")
    public AxleType axleType = AxleType.UNDEFINED;

    @Configurable(name = "es_examples.vehicle.wheel.radius", tips = "es_examples.vehicle.wheel.radius.tips")
    @ConfigNumber(range = {0.01, 10}, wheel = 0.01)
    public float wheelRadius = 0.32f;

    @Configurable(name = "es_examples.vehicle.wheel.mass", tips = "es_examples.vehicle.wheel.mass.tips")
    @ConfigNumber(range = {0.01, 10000}, wheel = 1)
    public float wheelMass = 20f;

    @Configurable(name = "es_examples.vehicle.wheel.sweep_shape", tips = "es_examples.vehicle.wheel.sweep_shape.tips")
    public SweepShape sweepShape = SweepShape.RAYCAST;

    @Configurable(name = "es_examples.vehicle.wheel.friction_force_multiplier",
            tips = "es_examples.vehicle.wheel.friction_force_multiplier.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    public float frictionForceMultiplier = 2f;

    /** @implNote Unreal 1000 x 100 (see the package notes). */
    @Configurable(name = "es_examples.vehicle.wheel.cornering_stiffness",
            tips = "es_examples.vehicle.wheel.cornering_stiffness.tips")
    @ConfigNumber(range = {0, 100000000}, wheel = 1000)
    public float corneringStiffness = 100000f;

    /** Slip angle in degrees to sideways force in newtons; empty means {@link #corneringStiffness} is used. */
    @Configurable(name = "es_examples.vehicle.wheel.lateral_slip_graph",
            tips = "es_examples.vehicle.wheel.lateral_slip_graph.tips")
    public RichCurve lateralSlipGraph = new RichCurve();

    @Configurable(name = "es_examples.vehicle.wheel.lateral_slip_graph_multiplier",
            tips = "es_examples.vehicle.wheel.lateral_slip_graph_multiplier.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.1)
    public float lateralSlipGraphMultiplier = 1f;

    @Configurable(name = "es_examples.vehicle.wheel.side_slip_modifier",
            tips = "es_examples.vehicle.wheel.side_slip_modifier.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.05)
    public float sideSlipModifier = 1f;

    @Configurable(name = "es_examples.vehicle.wheel.slip_threshold",
            tips = "es_examples.vehicle.wheel.slip_threshold.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    public float slipThreshold = 0.2f;

    @Configurable(name = "es_examples.vehicle.wheel.skid_threshold",
            tips = "es_examples.vehicle.wheel.skid_threshold.tips")
    @ConfigNumber(range = {0, 100}, wheel = 0.05)
    public float skidThreshold = 0.2f;

    @Configurable(name = "es_examples.vehicle.wheel.max_wheelspin_rotation",
            tips = "es_examples.vehicle.wheel.max_wheelspin_rotation.tips")
    @ConfigNumber(range = {0, 1000}, wheel = 1)
    public float maxWheelspinRotation = 30f;

    @Configurable(name = "es_examples.vehicle.wheel.affected_by_steering",
            tips = "es_examples.vehicle.wheel.affected_by_steering.tips")
    public boolean affectedBySteering = false;

    @Configurable(name = "es_examples.vehicle.wheel.max_steer_angle",
            tips = "es_examples.vehicle.wheel.max_steer_angle.tips")
    @ConfigNumber(range = {0, 90}, wheel = 1)
    public float maxSteerAngle = 50f;

    @Configurable(name = "es_examples.vehicle.wheel.affected_by_engine",
            tips = "es_examples.vehicle.wheel.affected_by_engine.tips")
    public boolean affectedByEngine = false;

    @Configurable(name = "es_examples.vehicle.wheel.affected_by_brake",
            tips = "es_examples.vehicle.wheel.affected_by_brake.tips")
    public boolean affectedByBrake = true;

    @Configurable(name = "es_examples.vehicle.wheel.affected_by_handbrake",
            tips = "es_examples.vehicle.wheel.affected_by_handbrake.tips")
    public boolean affectedByHandbrake = false;

    @Configurable(name = "es_examples.vehicle.wheel.max_brake_torque",
            tips = "es_examples.vehicle.wheel.max_brake_torque.tips")
    @ConfigNumber(range = {0, 1000000}, wheel = 50)
    public float maxBrakeTorque = 1500f;

    @Configurable(name = "es_examples.vehicle.wheel.max_hand_brake_torque",
            tips = "es_examples.vehicle.wheel.max_hand_brake_torque.tips")
    @ConfigNumber(range = {0, 1000000}, wheel = 50)
    public float maxHandBrakeTorque = 3000f;

    @Configurable(name = "es_examples.vehicle.wheel.abs_enabled", tips = "es_examples.vehicle.wheel.abs_enabled.tips")
    public boolean absEnabled = false;

    @Configurable(name = "es_examples.vehicle.wheel.traction_control_enabled",
            tips = "es_examples.vehicle.wheel.traction_control_enabled.tips")
    public boolean tractionControlEnabled = false;

    @Configurable(name = "es_examples.vehicle.wheel.external_torque_combine_method",
            tips = "es_examples.vehicle.wheel.external_torque_combine_method.tips")
    public TorqueCombineMethod externalTorqueCombineMethod = TorqueCombineMethod.NONE;

    @Configurable(name = "es_examples.vehicle.wheel.suspension_axis",
            tips = "es_examples.vehicle.wheel.suspension_axis.tips")
    public Vector3f suspensionAxis = new Vector3f(0, -1, 0);

    @Configurable(name = "es_examples.vehicle.wheel.suspension_force_offset",
            tips = "es_examples.vehicle.wheel.suspension_force_offset.tips")
    public Vector3f suspensionForceOffset = new Vector3f();

    @Configurable(name = "es_examples.vehicle.wheel.suspension_max_raise",
            tips = "es_examples.vehicle.wheel.suspension_max_raise.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float suspensionMaxRaise = 0.1f;

    @Configurable(name = "es_examples.vehicle.wheel.suspension_max_drop",
            tips = "es_examples.vehicle.wheel.suspension_max_drop.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.01)
    public float suspensionMaxDrop = 0.1f;

    /** @implNote Unreal 250 x 100 (see the package notes). */
    @Configurable(name = "es_examples.vehicle.wheel.spring_rate", tips = "es_examples.vehicle.wheel.spring_rate.tips")
    @ConfigNumber(range = {0, 100000000}, wheel = 500)
    public float springRate = 25000f;

    @Configurable(name = "es_examples.vehicle.wheel.suspension_damping_ratio",
            tips = "es_examples.vehicle.wheel.suspension_damping_ratio.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float suspensionDampingRatio = 0.5f;

    @Configurable(name = "es_examples.vehicle.wheel.suspension_smoothing",
            tips = "es_examples.vehicle.wheel.suspension_smoothing.tips")
    @ConfigNumber(range = {0, SuspensionSim.MAX_SMOOTHING}, wheel = 1)
    public int suspensionSmoothing = 0;

    @Configurable(name = "es_examples.vehicle.wheel.wheel_load_ratio",
            tips = "es_examples.vehicle.wheel.wheel_load_ratio.tips")
    @ConfigNumber(range = {0, 1}, wheel = 0.05)
    public float wheelLoadRatio = 0.5f;

    @Configurable(name = "es_examples.vehicle.wheel.rollbar_scaling",
            tips = "es_examples.vehicle.wheel.rollbar_scaling.tips")
    @ConfigNumber(range = {0, 10}, wheel = 0.05)
    public float rollbarScaling = 0.15f;

    /** Takes every value from {@code other}, copying its vectors and curve. */
    public void copyFrom(WheelSetup other) {
        name = other.name;
        restPosition.set(other.restPosition);
        axleType = other.axleType;
        wheelRadius = other.wheelRadius;
        wheelMass = other.wheelMass;
        sweepShape = other.sweepShape;
        frictionForceMultiplier = other.frictionForceMultiplier;
        corneringStiffness = other.corneringStiffness;
        lateralSlipGraph.set(other.lateralSlipGraph);
        lateralSlipGraphMultiplier = other.lateralSlipGraphMultiplier;
        sideSlipModifier = other.sideSlipModifier;
        slipThreshold = other.slipThreshold;
        skidThreshold = other.skidThreshold;
        maxWheelspinRotation = other.maxWheelspinRotation;
        affectedBySteering = other.affectedBySteering;
        maxSteerAngle = other.maxSteerAngle;
        affectedByEngine = other.affectedByEngine;
        affectedByBrake = other.affectedByBrake;
        affectedByHandbrake = other.affectedByHandbrake;
        maxBrakeTorque = other.maxBrakeTorque;
        maxHandBrakeTorque = other.maxHandBrakeTorque;
        absEnabled = other.absEnabled;
        tractionControlEnabled = other.tractionControlEnabled;
        externalTorqueCombineMethod = other.externalTorqueCombineMethod;
        suspensionAxis.set(other.suspensionAxis);
        suspensionForceOffset.set(other.suspensionForceOffset);
        suspensionMaxRaise = other.suspensionMaxRaise;
        suspensionMaxDrop = other.suspensionMaxDrop;
        springRate = other.springRate;
        suspensionDampingRatio = other.suspensionDampingRatio;
        suspensionSmoothing = other.suspensionSmoothing;
        wheelLoadRatio = other.wheelLoadRatio;
        rollbarScaling = other.rollbarScaling;
    }

    public WheelSetup copy() {
        WheelSetup out = new WheelSetup();
        out.copyFrom(this);
        return out;
    }

    /** Suspension travel from full droop to full compression, metres. */
    public double maxLength() {
        return (double) suspensionMaxRaise + suspensionMaxDrop;
    }

    /** Replaces the wheels of {@code into} with copies of {@code from}'s. */
    public static void copyList(List<WheelSetup> into, List<WheelSetup> from) {
        if (into == from) {
            return;
        }
        if (into.size() == from.size()) {
            // a tick's settings are derived like this every tick a modifier runs: into the wheels already there
            for (int i = 0; i < into.size(); i++) {
                into.get(i).copyFrom(from.get(i));
            }
            return;
        }
        into.clear();
        for (WheelSetup w : from) {
            into.add(w.copy());
        }
    }
}
