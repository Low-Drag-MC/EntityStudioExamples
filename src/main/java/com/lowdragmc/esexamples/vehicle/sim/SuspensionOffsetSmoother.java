package com.lowdragmc.esexamples.vehicle.sim;

import java.util.Arrays;

/**
 * Smooths each wheel's suspension offset for drawing the wheel, per rendered frame: moves toward the simulated offset
 * by a share set by the wheel's smoothing, and drops the wheel fully when its probe found nothing. Visual only; one per
 * drawn car, not part of the simulation state.
 *
 * @implNote The cached path of {@code UChaosWheeledVehicleMovementComponent::GetSuspensionOffset}
 *     (ChaosWheeledVehicleMovementComponent.cpp:2852-2892, the default since {@code p.Vehicle.CacheSuspensionOffset} is
 *     on), which interpolates by {@code 1 - smoothing / 11} on top of the averaging {@link SuspensionSim#springLength}
 *     already did.
 */
public final class SuspensionOffsetSmoother {

    private double[] cached = new double[0];
    private boolean[] valid = new boolean[0];

    /** The offset to draw wheel {@code index} at this frame, metres above its resting position. */
    public double update(int index, WheelSetup setup, WheelStatus status) {
        ensure(index + 1);
        double offset;
        if (status.inContact) {
            double target = status.suspensionOffset;
            if (valid[index]) {
                double interpolation = 1.0 - setup.suspensionSmoothing / 11.0;
                offset = cached[index] + (target - cached[index]) * interpolation;
            } else {
                offset = target;
            }
            offset = Math.max(-setup.suspensionMaxDrop, Math.min(setup.suspensionMaxRaise, offset));
        } else {
            offset = -setup.suspensionMaxDrop;
        }
        valid[index] = true;
        cached[index] = offset;
        return offset;
    }

    /** Forgets every wheel, as after a teleport. */
    public void reset() {
        Arrays.fill(valid, false);
    }

    private void ensure(int size) {
        if (cached.length < size) {
            cached = Arrays.copyOf(cached, size);
            valid = Arrays.copyOf(valid, size);
        }
    }
}
