package com.lowdragmc.esexamples.vehicle.sim;

/**
 * One wheel's spring and damper.
 *
 * @implNote Unreal {@code FSimpleSuspensionSim} (SuspensionSystem.h:103-215, SuspensionSystem.cpp:8-52). Its raycast
 *     safety margin is always 0 (SuspensionSystem.h:43, never set) and is left out.
 */
public final class SuspensionSim {

    /** Most steps the visual smoothing can average; Unreal's {@code NUM_SUS_AVERAGING}. */
    public static final int MAX_SMOOTHING = 10;

    private SuspensionSim() {}

    /**
     * Takes the probe's length (Unreal's convention, see {@link WheelHit#distance}) as the wheel's place on its
     * travel.
     *
     * @implNote {@code SetSuspensionLength}, SuspensionSystem.h:124-129.
     */
    public static void setSuspensionLength(WheelSetup s, WheelState w, double length, double wheelRadius) {
        w.displacementInput = Math.max(0, length - wheelRadius);
        w.springDisplacement = s.maxLength() - w.displacementInput;
    }

    /** The probe length of a wheel that found nothing. {@code GetTraceLength}, SuspensionSystem.h:174-177. */
    public static double traceLength(WheelSetup s) {
        return (double) s.suspensionMaxRaise + s.suspensionMaxDrop + s.wheelRadius;
    }

    /**
     * Spring plus damper force for this step; positive pushes the body up.
     *
     * @implNote {@code Simulate}, SuspensionSystem.cpp:43-52. Compression and rebound damping are the same value in
     *     Unreal (both set from the damping ratio, ChaosWheeledVehicleMovementComponent.cpp:1665-1666), so one
     *     {@code damping} is passed.
     */
    public static double simulate(WheelSetup s, WheelState w, double damping, double dt) {
        double springSpeed = (w.lastDisplacement - w.springDisplacement) / dt;
        double stiffnessForce = w.springDisplacement * s.springRate;
        double dampingForce = springSpeed * damping;
        w.suspensionForce = stiffnessForce - dampingForce;
        w.lastDisplacement = w.springDisplacement;
        return w.suspensionForce;
    }

    /**
     * The spring's length below full compression, negative, averaged over the last
     * {@link WheelSetup#suspensionSmoothing} calls when smoothing is on. Each call with smoothing on records a
     * sample, as in Unreal.
     *
     * @implNote {@code GetSpringLength}, SuspensionSystem.cpp:8-41.
     */
    public static double springLength(WheelSetup s, WheelState w) {
        int smoothing = Math.min(s.suspensionSmoothing, MAX_SMOOTHING);
        double value = w.springDisplacement - s.maxLength();
        if (smoothing <= 0) {
            return value;
        }
        if (w.averagingNum < smoothing) {
            w.averagingNum++;
        }
        w.averaging[w.averagingCount++] = value;
        if (w.averagingCount >= smoothing) {
            w.averagingCount = 0;
        }
        double total = 0;
        for (int i = 0; i < w.averagingNum; i++) {
            total += w.averaging[i];
        }
        return total / w.averagingNum;
    }

    /** Wheel centre above its resting position. {@code GetSuspensionOffset}, SuspensionSystem.h:194-197. */
    public static double suspensionOffset(WheelSetup s, WheelState w) {
        return s.suspensionMaxRaise + springLength(s, w);
    }

    /** 0 fully raised to 1 fully dropped. {@code GetNormalizedLength}, SuspensionSystem.h:131-141. */
    public static double normalizedLength(WheelSetup s, WheelState w) {
        double max = s.maxLength();
        double n = max > VehicleSimulation.SMALL_NUMBER ? w.displacementInput / max : 1;
        return Math.max(0, Math.min(1, n));
    }

    /**
     * Damping that gives {@code dampingRatio} of critical damping for the sprung mass.
     *
     * @implNote {@code FSuspensionUtility::ComputeDamping}, SuspensionUtility.h:53-58.
     */
    public static double damping(double springRate, double sprungMass, double dampingRatio) {
        if (sprungMass <= 0) {
            return 0;
        }
        double ratio = Math.max(0, Math.min(1, dampingRatio));
        return ratio * 2 * sprungMass * Math.sqrt(springRate / sprungMass);
    }
}
