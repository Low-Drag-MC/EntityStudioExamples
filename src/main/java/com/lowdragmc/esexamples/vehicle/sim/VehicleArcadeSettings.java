package com.lowdragmc.esexamples.vehicle.sim;

import com.lowdragmc.entitystudio.core.movement.MovementSettings;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsType;
import com.lowdragmc.entitystudio.core.movement.MovementSettingsTypes;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;

/**
 * Helpers that are not physics: turning the body directly from the pitch, roll and yaw inputs, pulling it back upright,
 * and holding its position and height.
 *
 * @implNote Unreal {@code FVehicleTorqueControlConfig}, {@code FVehicleTargetRotationControlConfig} and
 *     {@code FVehicleStabilizeControlConfig} (ChaosVehicleMovementComponent.h:84-290). {@code YawFromSteering} and
 *     {@code RollFromSteering} are left out: the simulation never reads them.
 */
public class VehicleArcadeSettings implements MovementSettings {

    public static final MovementSettingsType<VehicleArcadeSettings> TYPE = MovementSettingsTypes.register(
            "es_examples_vehicle:vehicle_arcade", VehicleArcadeSettings.class, VehicleArcadeSettings::new);

    @Configurable(name = "es_examples_vehicle.arcade.torque_control",
            tips = "es_examples_vehicle.arcade.torque_control.tips", subConfigurable = true)
    public final TorqueControl torqueControl = new TorqueControl();

    @Configurable(name = "es_examples_vehicle.arcade.target_rotation",
            tips = "es_examples_vehicle.arcade.target_rotation.tips", subConfigurable = true)
    public final TargetRotationControl targetRotationControl = new TargetRotationControl();

    @Configurable(name = "es_examples_vehicle.arcade.stabilize", tips = "es_examples_vehicle.arcade.stabilize.tips",
            subConfigurable = true)
    public final StabilizeControl stabilizeControl = new StabilizeControl();

    @Override
    public MovementSettingsType<?> type() {
        return TYPE;
    }

    @Override
    public String displayName() {
        return "es_examples_vehicle.arcade";
    }

    @Override
    public void copyFrom(MovementSettings other) {
        if (other instanceof VehicleArcadeSettings from) {
            torqueControl.copyFrom(from.torqueControl);
            targetRotationControl.copyFrom(from.targetRotationControl);
            stabilizeControl.copyFrom(from.stabilizeControl);
        }
    }

    /** Turning the body straight from the inputs; every value is an angular acceleration in rad/s^2. */
    public static final class TorqueControl {

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.enabled",
                tips = "es_examples_vehicle.arcade.torque_control.enabled.tips")
        public boolean enabled = false;

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.yaw_torque_scaling",
                tips = "es_examples_vehicle.arcade.torque_control.yaw_torque_scaling.tips")
        @ConfigNumber(range = {-1000, 1000}, wheel = 0.1)
        public float yawTorqueScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.yaw_from_roll_torque_scaling",
                tips = "es_examples_vehicle.arcade.torque_control.yaw_from_roll_torque_scaling.tips")
        @ConfigNumber(range = {-1000, 1000}, wheel = 0.1)
        public float yawFromRollTorqueScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.pitch_torque_scaling",
                tips = "es_examples_vehicle.arcade.torque_control.pitch_torque_scaling.tips")
        @ConfigNumber(range = {-1000, 1000}, wheel = 0.1)
        public float pitchTorqueScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.roll_torque_scaling",
                tips = "es_examples_vehicle.arcade.torque_control.roll_torque_scaling.tips")
        @ConfigNumber(range = {-1000, 1000}, wheel = 0.1)
        public float rollTorqueScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.torque_control.rotation_damping",
                tips = "es_examples_vehicle.arcade.torque_control.rotation_damping.tips")
        @ConfigNumber(range = {0, 100}, wheel = 0.01)
        public float rotationDamping = 0.02f;

        public void copyFrom(TorqueControl other) {
            enabled = other.enabled;
            yawTorqueScaling = other.yawTorqueScaling;
            yawFromRollTorqueScaling = other.yawFromRollTorqueScaling;
            pitchTorqueScaling = other.pitchTorqueScaling;
            rollTorqueScaling = other.rollTorqueScaling;
            rotationDamping = other.rotationDamping;
        }
    }

    /** Pulling the body's up axis toward world up, leaned by the steering and pitch inputs. */
    public static final class TargetRotationControl {

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.enabled",
                tips = "es_examples_vehicle.arcade.target_rotation.enabled.tips")
        public boolean enabled = false;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.roll_vs_speed_enabled",
                tips = "es_examples_vehicle.arcade.target_rotation.roll_vs_speed_enabled.tips")
        public boolean rollVsSpeedEnabled = false;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.roll_control_scaling",
                tips = "es_examples_vehicle.arcade.target_rotation.roll_control_scaling.tips")
        @ConfigNumber(range = {-100, 100}, wheel = 0.01)
        public float rollControlScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.roll_max_angle",
                tips = "es_examples_vehicle.arcade.target_rotation.roll_max_angle.tips")
        @ConfigNumber(range = {0, 180}, wheel = 1)
        public float rollMaxAngle = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.pitch_control_scaling",
                tips = "es_examples_vehicle.arcade.target_rotation.pitch_control_scaling.tips")
        @ConfigNumber(range = {-100, 100}, wheel = 0.01)
        public float pitchControlScaling = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.pitch_max_angle",
                tips = "es_examples_vehicle.arcade.target_rotation.pitch_max_angle.tips")
        @ConfigNumber(range = {0, 180}, wheel = 1)
        public float pitchMaxAngle = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.rotation_stiffness",
                tips = "es_examples_vehicle.arcade.target_rotation.rotation_stiffness.tips")
        @ConfigNumber(range = {0, 10000}, wheel = 0.5)
        public float rotationStiffness = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.rotation_damping",
                tips = "es_examples_vehicle.arcade.target_rotation.rotation_damping.tips")
        @ConfigNumber(range = {0, 1000}, wheel = 0.05)
        public float rotationDamping = 0.2f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.max_accel",
                tips = "es_examples_vehicle.arcade.target_rotation.max_accel.tips")
        @ConfigNumber(range = {0, 10000}, wheel = 0.5)
        public float maxAccel = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.auto_centre_roll_strength",
                tips = "es_examples_vehicle.arcade.target_rotation.auto_centre_roll_strength.tips")
        @ConfigNumber(range = {0, 100}, wheel = 0.05)
        public float autoCentreRollStrength = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.auto_centre_pitch_strength",
                tips = "es_examples_vehicle.arcade.target_rotation.auto_centre_pitch_strength.tips")
        @ConfigNumber(range = {0, 100}, wheel = 0.05)
        public float autoCentrePitchStrength = 0f;

        @Configurable(name = "es_examples_vehicle.arcade.target_rotation.auto_centre_yaw_strength",
                tips = "es_examples_vehicle.arcade.target_rotation.auto_centre_yaw_strength.tips")
        @ConfigNumber(range = {0, 100}, wheel = 0.05)
        public float autoCentreYawStrength = 0f;

        public void copyFrom(TargetRotationControl other) {
            enabled = other.enabled;
            rollVsSpeedEnabled = other.rollVsSpeedEnabled;
            rollControlScaling = other.rollControlScaling;
            rollMaxAngle = other.rollMaxAngle;
            pitchControlScaling = other.pitchControlScaling;
            pitchMaxAngle = other.pitchMaxAngle;
            rotationStiffness = other.rotationStiffness;
            rotationDamping = other.rotationDamping;
            maxAccel = other.maxAccel;
            autoCentreRollStrength = other.autoCentreRollStrength;
            autoCentrePitchStrength = other.autoCentrePitchStrength;
            autoCentreYawStrength = other.autoCentreYawStrength;
        }
    }

    /** Forces cancelling the body's velocity: vertical to hold height, horizontal to hold position. */
    public static final class StabilizeControl {

        @Configurable(name = "es_examples_vehicle.arcade.stabilize.enabled",
                tips = "es_examples_vehicle.arcade.stabilize.enabled.tips")
        public boolean enabled = false;

        @Configurable(name = "es_examples_vehicle.arcade.stabilize.altitude_hold",
                tips = "es_examples_vehicle.arcade.stabilize.altitude_hold.tips")
        @ConfigNumber(range = {0, 1000}, wheel = 0.5)
        public float altitudeHoldZ = 4f;

        @Configurable(name = "es_examples_vehicle.arcade.stabilize.position_hold",
                tips = "es_examples_vehicle.arcade.stabilize.position_hold.tips")
        @ConfigNumber(range = {0, 1000}, wheel = 0.5)
        public float positionHoldXY = 8f;

        public void copyFrom(StabilizeControl other) {
            enabled = other.enabled;
            altitudeHoldZ = other.altitudeHoldZ;
            positionHoldXY = other.positionHoldXY;
        }
    }
}
