package com.lowdragmc.esexamples.vehicle.sim;

import java.util.List;

/**
 * Which wheels the engine drives and what share of its torque each gets.
 *
 * @implNote Unreal {@code FTransmissionUtility::IsWheelPowered} and {@code GetTorqueRatioForWheel}
 *     (TransmissionUtility.cpp:8-123), applied in {@code SetupVehicle} (ChaosWheeledVehicleMovementComponent.cpp:
 *     1551-1561). Unreal decides each wheel's power and its share in one loop, so a wheel with an undefined axle could
 *     count the drivers before or after their own update; here every wheel's power is decided first.
 */
public final class Differential {

    private Differential() {}

    /** Whether each wheel is driven by the engine. */
    public static boolean[] powered(VehicleDifferentialSettings d, List<WheelSetup> wheels) {
        boolean[] out = new boolean[wheels.size()];
        for (int i = 0; i < out.length; i++) {
            WheelSetup w = wheels.get(i);
            out[i] = powered(d.differentialType, w.axleType, w.affectedByEngine);
        }
        return out;
    }

    static boolean powered(DifferentialType type, AxleType axle, boolean engineEnabled) {
        if (type == DifferentialType.UNDEFINED || axle == AxleType.UNDEFINED) {
            return engineEnabled;
        }
        return switch (type) {
            case ALL_WHEEL_DRIVE -> true;
            case FRONT_WHEEL_DRIVE -> axle == AxleType.FRONT;
            case REAR_WHEEL_DRIVE -> axle == AxleType.REAR;
            case UNDEFINED -> engineEnabled;
        };
    }

    /** Each wheel's share of the drive torque. */
    public static double[] torqueRatios(VehicleDifferentialSettings d, List<WheelSetup> wheels, boolean[] powered) {
        int n = wheels.size();
        double[] out = new double[n];
        int driven = 0;
        for (boolean p : powered) {
            if (p) {
                driven++;
            }
        }
        for (int i = 0; i < n; i++) {
            AxleType axle = wheels.get(i).axleType;
            if (d.differentialType == DifferentialType.UNDEFINED || axle == AxleType.UNDEFINED) {
                out[i] = powered[i] ? 1.0 / driven : 0;
            } else if (d.differentialType == DifferentialType.ALL_WHEEL_DRIVE) {
                double split = axle == AxleType.FRONT ? 1.0 - d.frontRearSplit : d.frontRearSplit;
                out[i] = split / countOnAxle(wheels, axle);
            } else if (d.differentialType == DifferentialType.FRONT_WHEEL_DRIVE && axle == AxleType.FRONT) {
                out[i] = 1.0 / countOnAxle(wheels, AxleType.FRONT);
            } else if (d.differentialType == DifferentialType.REAR_WHEEL_DRIVE && axle == AxleType.REAR) {
                out[i] = 1.0 / countOnAxle(wheels, AxleType.REAR);
            }
        }
        return out;
    }

    private static int countOnAxle(List<WheelSetup> wheels, AxleType axle) {
        int count = 0;
        for (WheelSetup w : wheels) {
            if (w.axleType == axle) {
                count++;
            }
        }
        return count;
    }
}
